package com.frontleaves.plugins.emoney.init;

import com.frontleaves.plugins.emoney.Emoney;
import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

/**
 * 监听器初始化器。
 * <p>
 * 负责注册所有 Bukkit 事件监听器。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
public final class ListenerInitializer {

    private final Emoney plugin;

    public ListenerInitializer(@NotNull Emoney plugin) {
        this.plugin = plugin;
    }

    /**
     * 注册所有事件监听器。
     *
     * @param config 配置持有者
     */
    public void register(@NotNull EmoneyConfig config) {
        var pm = Bukkit.getPluginManager();

        // TODO: 注册经济系统相关监听器
        // pm.registerEvents(new PlayerJoinListener(plugin, config), plugin);
    }
}
