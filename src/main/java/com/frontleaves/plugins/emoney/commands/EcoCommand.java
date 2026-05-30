package com.frontleaves.plugins.emoney.commands;

import com.frontleaves.plugins.emoney.Emoney;
import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.emoney.services.EconomyResult;
import com.frontleaves.plugins.emoney.services.EconomyService;
import com.frontleaves.plugins.emoney.grpc.EconomyGrpcService;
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

/**
 * {@code /eco} 管理员命令实现。
 * <p>
 * 支持设置、增加、扣除、重置玩家余额，以及向所有在线玩家发放或扣除货币。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
public class EcoCommand {

    private final Emoney plugin;
    private final EmoneyConfig config;
    private final EconomyService economyService;
    private final EconomyGrpcService economyGrpcService;

    /**
     * 构造经济管理员命令实例。
     *
     * @param plugin         插件主类实例
     * @param config         配置持有者
     * @param economyService 经济服务层
     */
    public EcoCommand(Emoney plugin, EmoneyConfig config, EconomyService economyService, EconomyGrpcService economyGrpcService) {
        this.plugin = plugin;
        this.config = config;
        this.economyService = economyService;
        this.economyGrpcService = economyGrpcService;
    }

    /**
     * 向命令注册器注册 {@code /eco} 命令。
     *
     * @param commands Paper Brigadier 命令注册器
     */
    public void register(@NotNull Commands commands) {
        commands.register(
                Commands.literal("eco")
                        .then(Commands.literal("set")
                                .requires(ctx -> ctx.getSender().hasPermission("frontleaves.emoney.admin.set"))
                                .then(Commands.argument("player", StringArgumentType.word())
                                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg())
                                                .executes(this::executeSet))))
                        .then(Commands.literal("add")
                                .requires(ctx -> ctx.getSender().hasPermission("frontleaves.emoney.admin.add"))
                                .then(Commands.argument("player", StringArgumentType.word())
                                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg())
                                                .executes(this::executeAdd))))
                        .then(Commands.literal("remove")
                                .requires(ctx -> ctx.getSender().hasPermission("frontleaves.emoney.admin.remove"))
                                .then(Commands.argument("player", StringArgumentType.word())
                                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg())
                                                .executes(this::executeRemove))))
                        .then(Commands.literal("reset")
                                .requires(ctx -> ctx.getSender().hasPermission("frontleaves.emoney.admin.reset"))
                                .then(Commands.argument("player", StringArgumentType.word())
                                        .executes(this::executeReset)))
                        .then(Commands.literal("giveall")
                                .requires(ctx -> ctx.getSender().hasPermission("frontleaves.emoney.admin.giveall"))
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg())
                                        .executes(this::executeGiveAll)))
                        .then(Commands.literal("takeall")
                                .requires(ctx -> ctx.getSender().hasPermission("frontleaves.emoney.admin.takeall"))
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg())
                                        .executes(this::executeTakeAll)))
                        .build(),
                "经济系统管理指令"
        );
    }

    /**
     * 执行 {@code /eco set <player> <amount>} — 设置指定玩家余额。
     *
     * @param ctx 命令上下文
     * @return 命令执行结果
     */
    private int executeSet(@NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String playerName = StringArgumentType.getString(ctx, "player");
        double amount = DoubleArgumentType.getDouble(ctx, "amount");

        if (amount < 0) {
            PluginMessage.sendConfigMessage(config, sender, "error.invalid-amount");
            return 0;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            PluginMessage.sendConfigMessage(config, sender, "error.player-not-found", "player", playerName);
            return 0;
        }

        EconomyResult result = economyService.setBalance(target, amount);
        if (result == EconomyResult.SUCCESS) {
            economyGrpcService.reportAdminOp(sender, target, amount, "set");
            PluginMessage.sendConfigMessage(config, sender, "eco.set",
                    "player", target.getName() != null ? target.getName() : playerName,
                    "balance", this.formatAmount(amount),
                    "currency", config.getDefaultCurrency());
            return 1;
        } else {
            PluginMessage.sendConfigMessage(config, sender, "error.provider-error");
            return 0;
        }
    }

    /**
     * 执行 {@code /eco add <player> <amount>} — 增加指定玩家余额。
     *
     * @param ctx 命令上下文
     * @return 命令执行结果
     */
    private int executeAdd(@NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String playerName = StringArgumentType.getString(ctx, "player");
        double amount = DoubleArgumentType.getDouble(ctx, "amount");

        if (amount <= 0) {
            PluginMessage.sendConfigMessage(config, sender, "error.invalid-amount");
            return 0;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            PluginMessage.sendConfigMessage(config, sender, "error.player-not-found", "player", playerName);
            return 0;
        }

        EconomyResult result = economyService.addBalance(target, amount);
        if (result == EconomyResult.SUCCESS) {
            economyGrpcService.reportAdminOp(sender, target, amount, "add");
            PluginMessage.sendConfigMessage(config, sender, "eco.add",
                    "player", target.getName() != null ? target.getName() : playerName,
                    "amount", this.formatAmount(amount),
                    "currency", config.getDefaultCurrency());
            return 1;
        } else {
            PluginMessage.sendConfigMessage(config, sender, "error.provider-error");
            return 0;
        }
    }

    /**
     * 执行 {@code /eco remove <player> <amount>} — 扣除指定玩家余额。
     *
     * @param ctx 命令上下文
     * @return 命令执行结果
     */
    private int executeRemove(@NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String playerName = StringArgumentType.getString(ctx, "player");
        double amount = DoubleArgumentType.getDouble(ctx, "amount");

        if (amount <= 0) {
            PluginMessage.sendConfigMessage(config, sender, "error.invalid-amount");
            return 0;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            PluginMessage.sendConfigMessage(config, sender, "error.player-not-found", "player", playerName);
            return 0;
        }

        EconomyResult result = economyService.removeBalance(target, amount);
        if (result == EconomyResult.SUCCESS) {
            economyGrpcService.reportAdminOp(sender, target, -amount, "remove");
            PluginMessage.sendConfigMessage(config, sender, "eco.remove",
                    "player", target.getName() != null ? target.getName() : playerName,
                    "amount", this.formatAmount(amount),
                    "currency", config.getDefaultCurrency());
            return 1;
        } else if (result == EconomyResult.INSUFFICIENT_FUNDS) {
            PluginMessage.sendConfigMessage(config, sender, "eco.insufficient",
                    "player", target.getName() != null ? target.getName() : playerName);
            return 0;
        } else {
            PluginMessage.sendConfigMessage(config, sender, "error.provider-error");
            return 0;
        }
    }

    /**
     * 执行 {@code /eco reset <player>} — 重置指定玩家余额为默认值。
     *
     * @param ctx 命令上下文
     * @return 命令执行结果
     */
    private int executeReset(@NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String playerName = StringArgumentType.getString(ctx, "player");

        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            PluginMessage.sendConfigMessage(config, sender, "error.player-not-found", "player", playerName);
            return 0;
        }

        double defaultBalance = config.getDefaultBalance();
        EconomyResult result = economyService.setBalance(target, defaultBalance);
        if (result == EconomyResult.SUCCESS) {
            economyGrpcService.reportAdminOp(sender, target, defaultBalance, "reset");
            PluginMessage.sendConfigMessage(config, sender, "eco.reset",
                    "player", target.getName() != null ? target.getName() : playerName);
            return 1;
        } else {
            PluginMessage.sendConfigMessage(config, sender, "error.provider-error");
            return 0;
        }
    }

    /**
     * 执行 {@code /eco giveall <amount>} — 向所有在线玩家发放货币。
     *
     * @param ctx 命令上下文
     * @return 命令执行结果
     */
    private int executeGiveAll(@NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        double amount = DoubleArgumentType.getDouble(ctx, "amount");

        if (amount <= 0) {
            PluginMessage.sendConfigMessage(config, sender, "error.invalid-amount");
            return 0;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            economyService.addBalance(player, amount);
        }

        PluginMessage.sendConfigMessage(config, sender, "eco.giveall",
                "amount", this.formatAmount(amount),
                "currency", config.getDefaultCurrency());
        return 1;
    }

    /**
     * 执行 {@code /eco takeall <amount>} — 从所有在线玩家扣除货币。
     *
     * @param ctx 命令上下文
     * @return 命令执行结果
     */
    private int executeTakeAll(@NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        double amount = DoubleArgumentType.getDouble(ctx, "amount");

        if (amount <= 0) {
            PluginMessage.sendConfigMessage(config, sender, "error.invalid-amount");
            return 0;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            EconomyResult result = economyService.removeBalance(player, amount);
            if (result == EconomyResult.INSUFFICIENT_FUNDS) {
                continue;
            }
        }

        PluginMessage.sendConfigMessage(config, sender, "eco.takeall",
                "amount", this.formatAmount(amount),
                "currency", config.getDefaultCurrency());
        return 1;
    }

    /**
     * 格式化金额，保留配置指定的小数位数。
     *
     * @param amount 原始金额
     * @return 格式化后的金额字符串
     */
    private String formatAmount(double amount) {
        return String.format("%." + config.getDecimalPlaces() + "f", amount);
    }
}
