package com.frontleaves.plugins.emoney.commands;

import com.frontleaves.plugins.emoney.Emoney;
import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.emoney.grpc.EconomyGrpcService;
import com.frontleaves.plugins.emoney.managers.PayLimitManager;
import com.frontleaves.plugins.emoney.services.EconomyResult;
import com.frontleaves.plugins.emoney.services.EconomyService;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.*;

/**
 * {@link PayCommand} gRPC 上报行为的单元测试。
 * <p>
 * 验证转账操作在成功和失败回滚场景下是否正确调用 {@link EconomyGrpcService#reportTransfer}。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PayCommand gRPC 上报测试")
class PayCommandGrpcTest {

    @Mock
    Emoney plugin;

    @Mock
    EmoneyConfig config;

    @Mock
    EconomyService economyService;

    @Mock
    PayLimitManager payLimitManager;

    @Mock
    EconomyGrpcService economyGrpcService;

    @Mock
    Player player;

    @Mock
    OfflinePlayer target;

    @Mock
    CommandSourceStack source;

    @Mock
    CommandContext<CommandSourceStack> ctx;

    private PayCommand payCommand;

    @BeforeEach
    void setUp() {
        lenient().when(config.getDecimalPlaces()).thenReturn(2);
        lenient().when(config.getDefaultCurrency()).thenReturn("coin");
        lenient().when(config.getPayMaxAmount()).thenReturn(100000.0);
        lenient().when(config.getPayMinAmount()).thenReturn(0.01);
        lenient().when(config.getPayDailyLimit()).thenReturn(500000.0);
        lenient().when(config.getPayCooldown()).thenReturn(10L);
        lenient().when(config.getMessage(anyString())).thenReturn("test message");

        payCommand = new PayCommand(plugin, config, economyService, payLimitManager, economyGrpcService);
    }

    @Test
    @DisplayName("转账成功应上报 reportTransfer")
    void paySuccess_reportsTransfer() throws Exception {
        UUID playerUuid = UUID.randomUUID();
        UUID targetUuid = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(playerUuid);
        lenient().when(player.getName()).thenReturn("SenderPlayer");
        when(target.getUniqueId()).thenReturn(targetUuid);
        lenient().when(target.getName()).thenReturn("TargetPlayer");
        when(source.getSender()).thenReturn(player);
        when(ctx.getSource()).thenReturn(source);
        when(ctx.getArgument("player", String.class)).thenReturn("targetPlayer");
        when(ctx.getArgument("amount", Double.class)).thenReturn(100.0);

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(() -> Bukkit.getOfflinePlayer("targetPlayer")).thenReturn(target);
            bukkitMock.when(Bukkit::getConsoleSender).thenReturn(mock(ConsoleCommandSender.class));
            bukkitMock.when(Bukkit::getScheduler).thenReturn(mock(BukkitScheduler.class));

            Player onlineTarget = mock(Player.class);
            when(target.getPlayer()).thenReturn(onlineTarget);
            when(payLimitManager.isReceivingEnabled(targetUuid)).thenReturn(true);
            when(payLimitManager.canPay(playerUuid, 100.0)).thenReturn(true);

            when(economyService.removeBalance(player, 100.0)).thenReturn(EconomyResult.SUCCESS);
            when(economyService.addBalance(target, 100.0)).thenReturn(EconomyResult.SUCCESS);

            invokeExecutePay();

            verify(economyGrpcService).reportTransfer(player, target, 100.0);
        }
    }

    @Test
    @DisplayName("转账失败回滚不应上报 reportTransfer")
    void payRollback_doesNotReportTransfer() throws Exception {
        UUID playerUuid = UUID.randomUUID();
        UUID targetUuid = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(playerUuid);
        lenient().when(player.getName()).thenReturn("SenderPlayer");
        when(target.getUniqueId()).thenReturn(targetUuid);
        when(source.getSender()).thenReturn(player);
        when(ctx.getSource()).thenReturn(source);
        when(ctx.getArgument("player", String.class)).thenReturn("targetPlayer");
        when(ctx.getArgument("amount", Double.class)).thenReturn(100.0);

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(() -> Bukkit.getOfflinePlayer("targetPlayer")).thenReturn(target);
            bukkitMock.when(Bukkit::getConsoleSender).thenReturn(mock(ConsoleCommandSender.class));
            bukkitMock.when(Bukkit::getScheduler).thenReturn(mock(BukkitScheduler.class));

            Player onlineTarget = mock(Player.class);
            when(target.getPlayer()).thenReturn(onlineTarget);
            when(payLimitManager.isReceivingEnabled(targetUuid)).thenReturn(true);
            when(payLimitManager.canPay(playerUuid, 100.0)).thenReturn(true);

            when(economyService.removeBalance(player, 100.0)).thenReturn(EconomyResult.SUCCESS);
            when(economyService.addBalance(target, 100.0)).thenReturn(EconomyResult.PROVIDER_ERROR);

            invokeExecutePay();

            verify(economyGrpcService, never()).reportTransfer(any(), any(), anyDouble());
        }
    }

    /**
     * 通过反射调用 {@link PayCommand#executePay} 私有方法。
     */
    @SuppressWarnings("unchecked")
    private void invokeExecutePay() throws Exception {
        Method method = PayCommand.class.getDeclaredMethod("executePay", CommandContext.class);
        method.setAccessible(true);
        method.invoke(payCommand, ctx);
    }
}
