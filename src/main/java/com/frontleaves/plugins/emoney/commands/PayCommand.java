package com.frontleaves.plugins.emoney.commands;

import com.frontleaves.plugins.emoney.Emoney;
import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.emoney.grpc.EconomyGrpcService;
import com.frontleaves.plugins.emoney.managers.PayLimitManager;
import com.frontleaves.plugins.emoney.services.EconomyResult;
import com.frontleaves.plugins.emoney.services.EconomyService;
import com.frontleaves.plugins.emoney.util.PluginMessage;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.DecimalFormat;

/**
 * 转账命令处理器。
 * <p>
 * 实现 {@code /pay <player> <amount>} 和 {@code /pay toggle} 指令。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 */
public class PayCommand {

    private final Emoney plugin;
    private final EmoneyConfig config;
    private final EconomyService economyService;
    private final PayLimitManager payLimitManager;
    private final EconomyGrpcService economyGrpcService;
    private final DecimalFormat decimalFormat;

    public PayCommand(Emoney plugin, EmoneyConfig config, EconomyService economyService, PayLimitManager payLimitManager, EconomyGrpcService economyGrpcService) {
        this.plugin = plugin;
        this.config = config;
        this.economyService = economyService;
        this.payLimitManager = payLimitManager;
        this.economyGrpcService = economyGrpcService;
        this.decimalFormat = new DecimalFormat("0." + "0".repeat(config.getDecimalPlaces()));
    }

    /**
     * 向命令注册器注册 {@code /pay} 命令。
     *
     * @param commands Paper 命令注册器
     */
    public void register(@NotNull Commands commands) {
        commands.register(
                Commands.literal("pay")
                        .then(Commands.literal("toggle")
                                .executes(this::executeToggle))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg())
                                        .executes(this::executePay)))
                        .build(),
                "转账给其他玩家"
        );
    }

    private int executePay(@NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        CommandSender sender = source.getSender();

        if (!(sender instanceof Player player)) {
            PluginMessage.sendConfigMessage(config, sender, "error.console-no-player");
            return 0;
        }

        String targetName = StringArgumentType.getString(ctx, "player");
        double amount = DoubleArgumentType.getDouble(ctx, "amount");

        if (amount <= 0) {
            PluginMessage.sendConfigMessage(config, sender, "error.invalid-amount");
            return 0;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
        if (player.getUniqueId().equals(target.getUniqueId())) {
            PluginMessage.sendConfigMessage(config, sender, "pay.self-pay");
            return 0;
        }

        Player onlineTarget = target.getPlayer();
        if (onlineTarget == null || !payLimitManager.isReceivingEnabled(target.getUniqueId())) {
            PluginMessage.sendConfigMessage(config, sender, "pay.disabled", "player", targetName);
            return 0;
        }

        if (!payLimitManager.canPay(player.getUniqueId(), amount)) {
            this.sendPayLimitMessage(player, amount);
            return 0;
        }

        EconomyResult withdrawResult = economyService.removeBalance(player, amount);
        if (withdrawResult == EconomyResult.INSUFFICIENT_FUNDS) {
            PluginMessage.sendConfigMessage(config, sender, "pay.insufficient",
                    "amount", decimalFormat.format(amount),
                    "currency", config.getDefaultCurrency());
            return 0;
        }
        if (withdrawResult != EconomyResult.SUCCESS) {
            PluginMessage.sendConfigMessage(config, sender, "error.provider-error");
            return 0;
        }

        EconomyResult depositResult = economyService.addBalance(target, amount);
        if (depositResult != EconomyResult.SUCCESS) {
            EconomyResult rollbackResult = economyService.addBalance(player, amount);
            if (rollbackResult != EconomyResult.SUCCESS) {
                PluginMessage.sendConfigConsole(config, "error.provider-error");
            }
            PluginMessage.sendConfigMessage(config, sender, "error.provider-error");
            return 0;
        }

        payLimitManager.recordPay(player.getUniqueId(), amount);

        economyGrpcService.reportTransfer(player, target, amount);

        PluginMessage.sendConfigMessage(config, sender, "pay.success",
                "target", targetName,
                "amount", decimalFormat.format(amount),
                "currency", config.getDefaultCurrency());

        PluginMessage.sendConfigMessage(config, target.getUniqueId(), "pay.received",
                "sender", player.getName(),
                "amount", decimalFormat.format(amount),
                "currency", config.getDefaultCurrency());

        return 1;
    }

    private int executeToggle(@NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        CommandSender sender = source.getSender();

        if (!(sender instanceof Player player)) {
            PluginMessage.sendConfigMessage(config, sender, "error.console-no-player");
            return 0;
        }

        boolean enabled = payLimitManager.toggleReceiving(player.getUniqueId());
        String key = enabled ? "pay.toggle-on" : "pay.toggle-off";
        PluginMessage.sendConfigMessage(config, sender, key);

        return 1;
    }

    private void sendPayLimitMessage(@NotNull Player player, double amount) {
        if (amount > config.getPayMaxAmount()) {
            PluginMessage.sendConfigMessage(config, player, "pay.max-amount",
                    "max", decimalFormat.format(config.getPayMaxAmount()),
                    "currency", config.getDefaultCurrency());
        } else if (amount < config.getPayMinAmount()) {
            PluginMessage.sendConfigMessage(config, player, "pay.min-amount",
                    "min", decimalFormat.format(config.getPayMinAmount()),
                    "currency", config.getDefaultCurrency());
        } else {
            // 当前 PayLimitManager 不暴露具体失败原因（daily-limit 或 cooldown），
            // 默认提示每日限额。若需精确区分，需在 PayLimitManager 中扩展查询 API。
            PluginMessage.sendConfigMessage(config, player, "pay.daily-limit",
                    "max", decimalFormat.format(config.getPayDailyLimit()),
                    "currency", config.getDefaultCurrency());
        }
    }
}
