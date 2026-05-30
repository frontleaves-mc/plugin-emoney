package com.frontleaves.plugins.emoney.commands;

import com.frontleaves.plugins.emoney.Emoney;
import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.emoney.grpc.EconomyGrpcService;
import com.frontleaves.plugins.emoney.services.EconomyResult;
import com.frontleaves.plugins.emoney.services.EconomyService;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.*;

/**
 * {@link EcoCommand} gRPC 上报行为的单元测试。
 * <p>
 * 验证管理员操作在成功/失败场景下是否正确调用 {@link EconomyGrpcService#reportAdminOp}，
 * 以及 giveall/takeall 等批量操作不应触发上报。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EcoCommand gRPC 上报测试")
class EcoCommandGrpcTest {

    @Mock
    Emoney plugin;

    @Mock
    EmoneyConfig config;

    @Mock
    EconomyService economyService;

    @Mock
    EconomyGrpcService economyGrpcService;

    @Mock
    CommandSender sender;

    @Mock
    OfflinePlayer target;

    @Mock
    CommandSourceStack source;

    @Mock
    CommandContext<CommandSourceStack> ctx;

    private EcoCommand ecoCommand;

    @BeforeEach
    void setUp() {
        lenient().when(config.getDecimalPlaces()).thenReturn(2);
        lenient().when(config.getDefaultCurrency()).thenReturn("coin");
        lenient().when(config.getDefaultBalance()).thenReturn(0.0);
        when(config.getMessage(anyString())).thenReturn("test message");
        when(source.getSender()).thenReturn(sender);
        when(ctx.getSource()).thenReturn(source);

        ecoCommand = new EcoCommand(plugin, config, economyService, economyGrpcService);
    }

    @Test
    @DisplayName("eco set 成功应上报 reportAdminOp")
    void setSuccess_reportsAdminOp() throws Exception {
        when(ctx.getArgument("player", String.class)).thenReturn("targetPlayer");
        when(ctx.getArgument("amount", Double.class)).thenReturn(100.0);

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(() -> Bukkit.getOfflinePlayer("targetPlayer")).thenReturn(target);
            bukkitMock.when(Bukkit::getConsoleSender).thenReturn(mock(ConsoleCommandSender.class));

            when(target.hasPlayedBefore()).thenReturn(true);
            when(target.getName()).thenReturn("TargetPlayer");
            when(economyService.setBalance(target, 100.0)).thenReturn(EconomyResult.SUCCESS);

            invokeExecute("executeSet");

            verify(economyGrpcService).reportAdminOp(sender, target, 100.0, "set");
        }
    }

    @Test
    @DisplayName("eco add 成功应上报 reportAdminOp")
    void addSuccess_reportsAdminOp() throws Exception {
        when(ctx.getArgument("player", String.class)).thenReturn("targetPlayer");
        when(ctx.getArgument("amount", Double.class)).thenReturn(50.0);

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(() -> Bukkit.getOfflinePlayer("targetPlayer")).thenReturn(target);
            bukkitMock.when(Bukkit::getConsoleSender).thenReturn(mock(ConsoleCommandSender.class));

            when(target.hasPlayedBefore()).thenReturn(true);
            when(target.getName()).thenReturn("TargetPlayer");
            when(economyService.addBalance(target, 50.0)).thenReturn(EconomyResult.SUCCESS);

            invokeExecute("executeAdd");

            verify(economyGrpcService).reportAdminOp(sender, target, 50.0, "add");
        }
    }

    @Test
    @DisplayName("eco remove 成功应上报 reportAdminOp（金额为负值）")
    void removeSuccess_reportsAdminOpWithNegativeAmount() throws Exception {
        when(ctx.getArgument("player", String.class)).thenReturn("targetPlayer");
        when(ctx.getArgument("amount", Double.class)).thenReturn(30.0);

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(() -> Bukkit.getOfflinePlayer("targetPlayer")).thenReturn(target);
            bukkitMock.when(Bukkit::getConsoleSender).thenReturn(mock(ConsoleCommandSender.class));

            when(target.hasPlayedBefore()).thenReturn(true);
            when(target.getName()).thenReturn("TargetPlayer");
            when(economyService.removeBalance(target, 30.0)).thenReturn(EconomyResult.SUCCESS);

            invokeExecute("executeRemove");

            verify(economyGrpcService).reportAdminOp(sender, target, -30.0, "remove");
        }
    }

    @Test
    @DisplayName("eco reset 成功应上报 reportAdminOp（余额为默认值）")
    void resetSuccess_reportsAdminOpWithDefaultBalance() throws Exception {
        when(ctx.getArgument("player", String.class)).thenReturn("targetPlayer");

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(() -> Bukkit.getOfflinePlayer("targetPlayer")).thenReturn(target);
            bukkitMock.when(Bukkit::getConsoleSender).thenReturn(mock(ConsoleCommandSender.class));

            when(target.hasPlayedBefore()).thenReturn(true);
            when(target.getName()).thenReturn("TargetPlayer");
            when(economyService.setBalance(target, 0.0)).thenReturn(EconomyResult.SUCCESS);

            invokeExecute("executeReset");

            verify(economyGrpcService).reportAdminOp(sender, target, 0.0, "reset");
        }
    }

    @Test
    @DisplayName("eco set 失败不应上报 reportAdminOp")
    void setFailure_doesNotReportAdminOp() throws Exception {
        when(ctx.getArgument("player", String.class)).thenReturn("targetPlayer");
        when(ctx.getArgument("amount", Double.class)).thenReturn(100.0);

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(() -> Bukkit.getOfflinePlayer("targetPlayer")).thenReturn(target);
            bukkitMock.when(Bukkit::getConsoleSender).thenReturn(mock(ConsoleCommandSender.class));

            when(target.hasPlayedBefore()).thenReturn(true);
            when(economyService.setBalance(target, 100.0)).thenReturn(EconomyResult.PROVIDER_ERROR);

            invokeExecute("executeSet");

            verify(economyGrpcService, never()).reportAdminOp(any(), any(), anyDouble(), anyString());
        }
    }

    @Test
    @DisplayName("eco giveall 不应上报 reportAdminOp")
    void giveAll_doesNotReportAdminOp() throws Exception {
        when(ctx.getArgument("amount", Double.class)).thenReturn(100.0);

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(Bukkit::getOnlinePlayers).thenReturn(Collections.emptyList());
            bukkitMock.when(Bukkit::getConsoleSender).thenReturn(mock(ConsoleCommandSender.class));

            invokeExecute("executeGiveAll");

            verify(economyGrpcService, never()).reportAdminOp(any(), any(), anyDouble(), anyString());
        }
    }

    @Test
    @DisplayName("eco takeall 不应上报 reportAdminOp")
    void takeAll_doesNotReportAdminOp() throws Exception {
        when(ctx.getArgument("amount", Double.class)).thenReturn(50.0);

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(Bukkit::getOnlinePlayers).thenReturn(Collections.emptyList());
            bukkitMock.when(Bukkit::getConsoleSender).thenReturn(mock(ConsoleCommandSender.class));

            invokeExecute("executeTakeAll");

            verify(economyGrpcService, never()).reportAdminOp(any(), any(), anyDouble(), anyString());
        }
    }

    /**
     * 通过反射调用 {@link EcoCommand} 的指定私有方法。
     *
     * @param methodName 私有方法名（如 {@code "executeSet"}）
     */
    @SuppressWarnings("unchecked")
    private void invokeExecute(String methodName) throws Exception {
        Method method = EcoCommand.class.getDeclaredMethod(methodName, CommandContext.class);
        method.setAccessible(true);
        method.invoke(ecoCommand, ctx);
    }
}
