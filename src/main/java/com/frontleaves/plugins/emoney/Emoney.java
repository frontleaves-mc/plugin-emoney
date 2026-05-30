package com.frontleaves.plugins.emoney;

import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.emoney.grpc.EconomyGrpcService;
import com.frontleaves.plugins.emoney.init.CommandInitializer;
import com.frontleaves.plugins.emoney.init.GrpcInitializer;
import com.frontleaves.plugins.emoney.init.ListenerInitializer;
import com.frontleaves.plugins.emoney.managers.PayLimitManager;
import com.frontleaves.plugins.emoney.papi.EmoneyPlaceholderExpansion;
import com.frontleaves.plugins.emoney.services.EconomyService;
import com.frontleaves.plugins.emoney.util.PluginMessage;
import com.frontleaves.plugins.lib.FrontleavesLib;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.yaml.NodeStyle;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;

/**
 * 锋楪经济系统插件主类。
 * <p>
 * 负责插件的生命周期管理，通过 init 包中的初始化器组装各模块依赖。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 */
public final class Emoney extends JavaPlugin {

    private EmoneyConfig emoneyConfig;
    private EconomyService economyService;
    private PayLimitManager payLimitManager;
    private EmoneyPlaceholderExpansion placeholderExpansion;
    private GrpcInitializer grpcInitializer;
    private EconomyGrpcService economyGrpcService;

    /**
     * 插件启动时调用。
     * <p>
     * 依次完成：保存默认配置、加载配置、注册监听器与命令、输出启动日志。
     */
    @Override
    public void onEnable() {
        mergeConfigDefaults();

        emoneyConfig = new EmoneyConfig(this);
        emoneyConfig.load();

        // 初始化 Vault hook
        RegisteredServiceProvider<Economy> rsp = this.getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp != null) {
            Economy economy = rsp.getProvider();
            economyService = new EconomyService(economy);
            PluginMessage.console(this).info("已连接到 Vault 经济系统");
        } else {
            PluginMessage.console(this).warning("未检测到 Vault 经济系统，经济功能将不可用");
            economyService = new EconomyService(null);
        }

        // 创建 PayLimitManager
        payLimitManager = new PayLimitManager(this, emoneyConfig);

        // 注册监听器
        new ListenerInitializer(this).register(emoneyConfig);

        // 注册 PAPI Expansion
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            placeholderExpansion = new EmoneyPlaceholderExpansion(economyService, emoneyConfig);
            placeholderExpansion.register();
            PluginMessage.console(this).info("已注册 PlaceholderAPI 占位符");
        }

        // 初始化 gRPC 经济审计连接
        if (FrontleavesLib.getInstance().isEmpty()) {
            PluginMessage.console(this).severe("未检测到 frontleaves-lib 插件，gRPC 经济审计功能不可用，插件将关闭");
            this.setEnabled(false);
            return;
        }
        economyGrpcService = new EconomyGrpcService(null);
        grpcInitializer = new GrpcInitializer(this, economyService, emoneyConfig);
        economyGrpcService = grpcInitializer.initialize();
        PluginMessage.console(this).info("gRPC 经济审计服务已启动");

        // 注册命令
        new CommandInitializer(this, emoneyConfig, economyService, payLimitManager, economyGrpcService).register();

        PluginMessage.console(this).info("插件启动完成");
    }

    /**
     * 插件停止时调用。
     */
    @Override
    public void onDisable() {
        if (grpcInitializer != null) {
            grpcInitializer.shutdown();
        }
        if (payLimitManager != null) {
            payLimitManager.onServerShutdown();
        }
        if (placeholderExpansion != null) {
            placeholderExpansion.unregister();
        }
        PluginMessage.console(this).warning("锋楪经济系统插件已停止");
    }

    /**
     * 合并默认配置：仅在配置文件不存在时生成默认配置；已存在时补充缺失的键。
     * <p>
     * 已有的用户修改不会被覆盖，仅补充 JAR 内默认配置中有但磁盘文件中缺失的键。
     * 仅当存在新增键时才回写磁盘，减少不必要的文件写入。
     */
    public void mergeConfigDefaults() {
        File configFile = new File(getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            saveDefaultConfig();
            return;
        }

        try {
            YamlConfigurationLoader diskLoader = YamlConfigurationLoader.builder()
                    .path(configFile.toPath())
                    .nodeStyle(NodeStyle.BLOCK)
                    .build();
            CommentedConfigurationNode existing = diskLoader.load();

            InputStream defaultStream = getResource("config.yml");
            if (defaultStream == null) {
                return;
            }
            YamlConfigurationLoader defaultLoader = YamlConfigurationLoader.builder()
                    .source(() -> new BufferedReader(new InputStreamReader(defaultStream, StandardCharsets.UTF_8)))
                    .build();
            CommentedConfigurationNode defaults = defaultLoader.load();

            long before = countLeafNodes(existing);
            existing.mergeFrom(defaults);
            long after = countLeafNodes(existing);

            if (after > before) {
                diskLoader.save(existing);
                getLogger().info("已补充新增的配置项到 config.yml");
            }
        } catch (ConfigurateException e) {
            getLogger().log(Level.WARNING, "合并默认配置时出错", e);
        }

        reloadConfig();
    }

    private long countLeafNodes(CommentedConfigurationNode node) {
        if (node.isMap()) {
            return node.childrenMap().values().stream()
                    .mapToLong(child -> countLeafNodes((CommentedConfigurationNode) child))
                    .sum();
        } else if (node.isList()) {
            return node.childrenList().stream()
                    .mapToLong(child -> countLeafNodes((CommentedConfigurationNode) child))
                    .sum();
        }
        return 1;
    }

    public EconomyService getEconomyService() {
        return economyService;
    }

    public PayLimitManager getPayLimitManager() {
        return payLimitManager;
    }

    public EmoneyConfig getEmoneyConfig() {
        return emoneyConfig;
    }

    public EconomyGrpcService getEconomyGrpcService() {
        return economyGrpcService;
    }
}
