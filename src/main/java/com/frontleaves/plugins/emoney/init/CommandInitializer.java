package com.frontleaves.plugins.emoney.init;

import com.frontleaves.plugins.emoney.Emoney;
import com.frontleaves.plugins.emoney.config.EmoneyConfig;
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

    public CommandInitializer(@NotNull Emoney plugin) {
        this.plugin = plugin;
    }

    /**
     * 注册所有命令。
     *
     * @param config 配置持有者
     */
    public void register(@NotNull EmoneyConfig config) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var r = event.registrar();

            // TODO: 注册经济系统相关命令
            // r.register("money", new MoneyCommand(plugin, config));
        });
    }
}
