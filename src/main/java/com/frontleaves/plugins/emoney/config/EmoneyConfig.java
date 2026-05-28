package com.frontleaves.plugins.emoney.config;

import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

/**
 * Emoney 插件配置持有者。
 * <p>
 * 管理插件运行时的所有配置值，支持通过 {@link #load()} 方法重新加载配置。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 */
public class EmoneyConfig {

    private final JavaPlugin plugin;

    private LangConfig langConfig;
    private String defaultCurrency = "coin";
    private double defaultBalance = 0.0;
    private int decimalPlaces = 2;

    @Contract(pure = true)
    public EmoneyConfig(@NotNull JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * 从插件配置文件重新加载所有配置值。
     * <p>
     * 调用此方法将刷新当前持有的所有配置项，支持运行时热重载。
     */
    public void load() {
        plugin.reloadConfig();
        var config = plugin.getConfig();

        String language = config.getString("language", "zh_CN");
        langConfig = new LangConfig(plugin, language);
        langConfig.load();

        defaultCurrency = config.getString("economy.default-currency", "coin");
        defaultBalance = config.getDouble("economy.default-balance", 0.0);
        decimalPlaces = config.getInt("economy.decimal-places", 2);
    }

    /**
     * 获取插件实例。
     *
     * @return JavaPlugin 实例
     */
    @Contract(pure = true)
    public @NotNull JavaPlugin getPlugin() {
        return plugin;
    }

    /**
     * 获取默认货币名称。
     *
     * @return 默认货币名称
     */
    @Contract(pure = true)
    public @NotNull String getDefaultCurrency() {
        return defaultCurrency;
    }

    /**
     * 获取玩家默认余额。
     *
     * @return 默认余额
     */
    @Contract(pure = true)
    public double getDefaultBalance() {
        return defaultBalance;
    }

    /**
     * 获取货币小数位数。
     *
     * @return 小数位数
     */
    @Contract(pure = true)
    public int getDecimalPlaces() {
        return decimalPlaces;
    }

    /**
     * 根据键获取消息模板。
     *
     * @param key 消息键
     * @return 消息模板字符串
     */
    @Contract(pure = true)
    public @NotNull String getMessage(@NotNull String key) {
        return langConfig.getMessage(key);
    }
}
