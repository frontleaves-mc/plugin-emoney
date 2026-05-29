package com.frontleaves.plugins.emoney.commands;

import com.frontleaves.plugins.emoney.Emoney;
import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.emoney.services.EconomyService;
import com.frontleaves.plugins.emoney.util.PluginMessage;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /money} 命令实现。
 * <p>
 * 支持玩家查询自身余额（{@code /money}）及管理员查询指定玩家余额（{@code /money <player>}）。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
public class MoneyCommand {

    private final Emoney plugin;
    private final EmoneyConfig config;
    private final EconomyService economyService;

    /**
     * 构造余额查询命令实例。
     *
     * @param plugin         插件主类实例
     * @param config         配置持有者
     * @param economyService 经济服务层
     */
    public MoneyCommand(
            @NotNull Emoney plugin,
            @NotNull EmoneyConfig config,
            @NotNull EconomyService economyService
    ) {
        this.plugin = plugin;
        this.config = config;
        this.economyService = economyService;
    }

    /**
     * 向命令注册器注册 {@code /money} 命令。
     *
     * @param commands Paper Brigadier 命令注册器
     */
    public void register(@NotNull Commands commands) {
        commands.register(
                Commands.literal("money")
                        .requires(ctx -> ctx.getSender().hasPermission("frontleaves.emoney.user"))
                        .executes(this::executeSelf)
                        .then(
                                Commands.argument("player", StringArgumentType.word())
                                        .requires(ctx -> ctx.getSender().hasPermission("frontleaves.emoney.admin"))
                                        .executes(this::executeOther)
                        )
                        .build(),
                "查询玩家余额"
        );
    }

    /**
     * 执行 {@code /money} — 查询发送者自身余额。
     *
     * @param ctx 命令上下文
     * @return 命令执行结果
     */
    private int executeSelf(@NotNull com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        if (!(sender instanceof Player player)) {
            PluginMessage.sendConfigMessage(config, sender, "error.console-no-player");
            return Command.SINGLE_SUCCESS;
        }

        double balance = this.economyService.getBalance(player);
        String formattedBalance = String.format("%." + config.getDecimalPlaces() + "f", balance);

        PluginMessage.sendConfigMessage(
                config,
                sender,
                "money.self",
                "balance", formattedBalance,
                "currency", config.getDefaultCurrency()
        );

        return Command.SINGLE_SUCCESS;
    }

    /**
     * 执行 {@code /money <player>} — 查询指定玩家余额。
     *
     * @param ctx 命令上下文
     * @return 命令执行结果
     */
    private int executeOther(@NotNull com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String playerName = StringArgumentType.getString(ctx, "player");

        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            PluginMessage.sendConfigMessage(
                    config,
                    sender,
                    "error.player-not-found",
                    "player", playerName
            );
            return Command.SINGLE_SUCCESS;
        }

        double balance = this.economyService.getBalance(target);
        String formattedBalance = String.format("%." + config.getDecimalPlaces() + "f", balance);

        PluginMessage.sendConfigMessage(
                config,
                sender,
                "money.other",
                "balance", formattedBalance,
                "currency", config.getDefaultCurrency(),
                "player", target.getName() != null ? target.getName() : playerName
        );

        return Command.SINGLE_SUCCESS;
    }
}
