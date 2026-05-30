package com.frontleaves.plugins.emoney.grpc;

import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.emoney.grpc.generated.BalanceQuery;
import com.frontleaves.plugins.emoney.grpc.generated.BalanceResult;
import com.frontleaves.plugins.emoney.services.EconomyService;
import com.frontleaves.plugins.lib.FrontleavesLib;
import com.frontleaves.plugins.lib.grpc.BidiStreamHandler;
import io.grpc.ManagedChannel;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * {@link BalanceStreamHandler} 的集成测试
 * <p>
 * 验证余额查询流的线程委托、离线玩家处理以及响应字段回显逻辑。
 * 使用 {@link MockedStatic} 模拟 Bukkit 和 FrontleavesLib 的静态方法，
 * 避免在测试中启动真实的 gRPC 服务器或 Paper 运行时。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BalanceStreamHandler 余额查询流测试")
class BalanceStreamHandlerTest {

    @Mock
    JavaPlugin plugin;

    @Mock
    ManagedChannel channel;

    @Mock
    EconomyService economyService;

    @Mock
    EmoneyConfig config;

    @Mock
    BidiStreamHandler<BalanceResult, BalanceQuery> mockBidiHandler;

    @Mock
    BukkitScheduler scheduler;

    @Mock
    OfflinePlayer offlinePlayer;

    @BeforeEach
    void setUp() {
        when(config.getDefaultCurrency()).thenReturn("coin");
    }

    /**
     * 辅助方法：在 MockedStatic 环境中构造 BalanceStreamHandler 并提取消息回调。
     *
     * @return 注册在 BidiStreamHandler 上的消息回调 Consumer
     */
    @SuppressWarnings("unchecked")
    private Consumer<BalanceQuery> setupHandlerAndCaptureCallback() {
        FrontleavesLib mockLib = mock(FrontleavesLib.class);
        doReturn(mockBidiHandler).when(mockLib).createBidiStreamHandler(any(), any(), any(), any(), any());
        when(plugin.getLogger()).thenReturn(Logger.getLogger("test"));

        MockedStatic<FrontleavesLib> flMock = mockStatic(FrontleavesLib.class);
        flMock.when(FrontleavesLib::getInstance).thenReturn(Optional.of(mockLib));

        new BalanceStreamHandler(plugin, channel, economyService, config);

        ArgumentCaptor<Consumer<BalanceQuery>> callbackCaptor = ArgumentCaptor.forClass(Consumer.class);
        verify(mockBidiHandler).onMessage(callbackCaptor.capture());

        // 将 MockedStatic 的生命周期交给调用方管理（通过 try-with-resources）
        // 但这里仅用于构造 handler，close 在外层处理
        flMock.close();

        return callbackCaptor.getValue();
    }

    @Test
    @DisplayName("onMessage 将 Vault 余额查询委托至 Bukkit 主线程执行")
    void onMessage_delegatesToBukkitMainThread() {
        Consumer<BalanceQuery> messageCallback = setupHandlerAndCaptureCallback();

        UUID playerUuid = UUID.randomUUID();
        BalanceQuery query = BalanceQuery.newBuilder()
                .setRequestId(42L)
                .setPlayerUuid(playerUuid.toString())
                .build();

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(Bukkit::getScheduler).thenReturn(scheduler);
            bukkitMock.when(() -> Bukkit.getOfflinePlayer(playerUuid)).thenReturn(offlinePlayer);

            BukkitTask mockTask = mock(BukkitTask.class);
            ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);
            when(scheduler.runTask(eq(plugin), runnableCaptor.capture())).thenReturn(mockTask);

            when(offlinePlayer.isOnline()).thenReturn(true);
            when(economyService.getBalance(offlinePlayer)).thenReturn(123.45);

            // 触发 gRPC 消息回调（模拟 Go 服务端发送余额查询）
            messageCallback.accept(query);

            // 验证已将任务委托至 Bukkit 主线程
            verify(scheduler).runTask(eq(plugin), any(Runnable.class));

            // 在测试线程中同步执行 Runnable，模拟主线程行为
            Runnable runnable = runnableCaptor.getValue();
            runnable.run();

            // 验证发送的响应包含正确的余额与货币信息
            ArgumentCaptor<BalanceResult> resultCaptor = ArgumentCaptor.forClass(BalanceResult.class);
            verify(mockBidiHandler).sendMessage(resultCaptor.capture());

            BalanceResult result = resultCaptor.getValue();
            assertEquals(42L, result.getRequestId());
            assertEquals(playerUuid.toString(), result.getPlayerUuid());
            assertTrue(result.getSuccess());
            assertEquals("coin", result.getCurrency());
            // 123.45 元 = 12345 分
            assertEquals(12345L, result.getBalance());
        }
    }

    @Test
    @DisplayName("离线玩家返回 success=false 且错误信息为玩家不在线")
    void onMessage_offlinePlayer_returnsNotOnlineError() {
        Consumer<BalanceQuery> messageCallback = setupHandlerAndCaptureCallback();

        UUID playerUuid = UUID.randomUUID();
        BalanceQuery query = BalanceQuery.newBuilder()
                .setRequestId(99L)
                .setPlayerUuid(playerUuid.toString())
                .build();

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(Bukkit::getScheduler).thenReturn(scheduler);
            bukkitMock.when(() -> Bukkit.getOfflinePlayer(playerUuid)).thenReturn(offlinePlayer);

            BukkitTask mockTask = mock(BukkitTask.class);
            ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);
            when(scheduler.runTask(eq(plugin), runnableCaptor.capture())).thenReturn(mockTask);

            // 模拟玩家既不在线也从未玩过
            when(offlinePlayer.isOnline()).thenReturn(false);
            when(offlinePlayer.hasPlayedBefore()).thenReturn(false);

            messageCallback.accept(query);

            // 同步执行主线程 Runnable
            runnableCaptor.getValue().run();

            ArgumentCaptor<BalanceResult> resultCaptor = ArgumentCaptor.forClass(BalanceResult.class);
            verify(mockBidiHandler).sendMessage(resultCaptor.capture());

            BalanceResult result = resultCaptor.getValue();
            assertEquals(99L, result.getRequestId());
            assertFalse(result.getSuccess());
            assertEquals("玩家不在线", result.getErrorMessage());
        }
    }

    @Test
    @DisplayName("BalanceResult 的 request_id 正确回显查询的 request_id")
    void onMessage_echoesRequestId() {
        Consumer<BalanceQuery> messageCallback = setupHandlerAndCaptureCallback();

        long expectedRequestId = 7777L;
        UUID playerUuid = UUID.randomUUID();
        BalanceQuery query = BalanceQuery.newBuilder()
                .setRequestId(expectedRequestId)
                .setPlayerUuid(playerUuid.toString())
                .build();

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(Bukkit::getScheduler).thenReturn(scheduler);
            bukkitMock.when(() -> Bukkit.getOfflinePlayer(playerUuid)).thenReturn(offlinePlayer);

            BukkitTask mockTask = mock(BukkitTask.class);
            ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);
            when(scheduler.runTask(eq(plugin), runnableCaptor.capture())).thenReturn(mockTask);

            when(offlinePlayer.isOnline()).thenReturn(true);
            when(economyService.getBalance(offlinePlayer)).thenReturn(0.0);

            messageCallback.accept(query);
            runnableCaptor.getValue().run();

            ArgumentCaptor<BalanceResult> resultCaptor = ArgumentCaptor.forClass(BalanceResult.class);
            verify(mockBidiHandler).sendMessage(resultCaptor.capture());

            BalanceResult result = resultCaptor.getValue();
            assertEquals(expectedRequestId, result.getRequestId());
        }
    }
}
