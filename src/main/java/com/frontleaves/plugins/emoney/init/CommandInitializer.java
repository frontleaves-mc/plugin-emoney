package com.frontleaves.plugins.emoney.init;

import com.frontleaves.plugins.emoney.Emoney;
import com.frontleaves.plugins.emoney.commands.EcoCommand;
import com.frontleaves.plugins.emoney.commands.MoneyCommand;
import com.frontleaves.plugins.emoney.commands.PayCommand;
import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.emoney.grpc.EconomyGrpcService;
import com.frontleaves.plugins.emoney.managers.PayLimitManager;
import com.frontleaves.plugins.emoney.services.EconomyService;
import com.frontleaves.plugins.emoney.util.PluginMessage;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.jetbrains.annotations.NotNull;

/**
 * 命令初始化器。
 * <p>
 * 负责通过 Paper {@link LifecycleEvents#COMMANDS} 注册所有命令。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
public final class CommandInitializer {

    private final Emoney plugin;
    private final EmoneyConfig config;
    private final EconomyService economyService;
    private final PayLimitManager payLimitManager;
    private final EconomyGrpcService economyGrpcService;

    public CommandInitializer(
            @NotNull Emoney plugin,
            @NotNull EmoneyConfig config,
            @NotNull EconomyService economyService,
            @NotNull PayLimitManager payLimitManager,
            @NotNull EconomyGrpcService economyGrpcService
    ) {
        this.plugin = plugin;
        this.config = config;
        this.economyService = economyService;
        this.payLimitManager = payLimitManager;
        this.economyGrpcService = economyGrpcService;
    }

    /**
     * 注册所有命令。
     */
    public void register() {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            Commands commands = event.registrar();

            try {
                new MoneyCommand(plugin, config, economyService).register(commands);
                new PayCommand(plugin, config, economyService, payLimitManager, economyGrpcService).register(commands);
                new EcoCommand(plugin, config, economyService, economyGrpcService).register(commands);

                PluginMessage.console(plugin).info("命令注册完成");
            } catch (Exception e) {
                PluginMessage.console(plugin).severe("命令注册失败: " + e.getMessage());
            }
        });
    }
}
