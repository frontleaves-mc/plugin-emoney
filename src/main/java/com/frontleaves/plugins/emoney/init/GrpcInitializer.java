package com.frontleaves.plugins.emoney.init;

import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.emoney.grpc.BalanceStreamHandler;
import com.frontleaves.plugins.emoney.grpc.EconomyGrpcService;
import com.frontleaves.plugins.emoney.grpc.TransactionStreamHandler;
import com.frontleaves.plugins.emoney.services.EconomyService;
import com.frontleaves.plugins.lib.FrontleavesLib;
import io.grpc.ManagedChannel;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/**
 * gRPC 服务初始化器，负责经济系统 gRPC 通道与流处理器的生命周期管理。
 * <p>
 * 执行流程：
 * <ol>
 *   <li>通过 {@link FrontleavesLib} 创建 gRPC 通道</li>
 *   <li>启动 {@link TransactionStreamHandler} 与 {@link BalanceStreamHandler}</li>
 *   <li>构建 {@link EconomyGrpcService} 门面并返回</li>
 *   <li>注册通道重载监听器，支持 {@code /frontleaves-lib reload} 热重建</li>
 * </ol>
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
public final class GrpcInitializer {

    private final JavaPlugin plugin;
    private final EconomyService economyService;
    private final EmoneyConfig config;

    private ManagedChannel channel;
    private TransactionStreamHandler transactionStreamHandler;
    private BalanceStreamHandler balanceStreamHandler;
    private EconomyGrpcService grpcService;

    /**
     * 构造 gRPC 初始化器。
     *
     * @param plugin         Bukkit 插件实例
     * @param economyService 经济服务，用于余额查询流
     * @param config         插件配置，用于获取默认货币等信息
     */
    public GrpcInitializer(
            @NotNull JavaPlugin plugin,
            @NotNull EconomyService economyService,
            @NotNull EmoneyConfig config
    ) {
        this.plugin = plugin;
        this.economyService = economyService;
        this.config = config;
    }

    /**
     * 初始化 gRPC 连接并启动所有流处理器。
     *
     * @return gRPC 服务门面实例
     * @throws IllegalStateException 当 FrontleavesLib 未加载时
     */
    public @NotNull EconomyGrpcService initialize() {
        FrontleavesLib lib = FrontleavesLib.getInstance()
                .orElseThrow(() -> new IllegalStateException("FrontleavesLib 未加载，请确保插件依赖配置正确"));

        channel = lib.createChannel("emoney");

        transactionStreamHandler = new TransactionStreamHandler(plugin, channel);
        transactionStreamHandler.start();

        balanceStreamHandler = new BalanceStreamHandler(plugin, channel, economyService, config);
        balanceStreamHandler.start();

        grpcService = new EconomyGrpcService(transactionStreamHandler);

        lib.registerPlugin("emoney", newChannel -> {
            channel = newChannel;
            shutdownStreamHandlers();

            transactionStreamHandler = new TransactionStreamHandler(plugin, channel);
            transactionStreamHandler.start();

            balanceStreamHandler = new BalanceStreamHandler(plugin, channel, economyService, config);
            balanceStreamHandler.start();

            grpcService = new EconomyGrpcService(transactionStreamHandler);

            plugin.getLogger().info("gRPC 通道已重建，流处理器已重启");
        });

        return grpcService;
    }

    /**
     * 关闭所有 gRPC 资源。
     * <p>
     * 按依赖逆序关闭：注销插件回调 → 关闭流处理器 → 关闭通道。
     */
    public void shutdown() {
        FrontleavesLib.getInstance().ifPresent(lib -> lib.unregisterPlugin("emoney"));

        shutdownStreamHandlers();

        if (channel != null && !channel.isShutdown()) {
            channel.shutdownNow();
        }
    }

    /**
     * 获取 gRPC 服务门面实例。
     *
     * @return gRPC 服务门面
     */
    public @NotNull EconomyGrpcService getGrpcService() {
        return grpcService;
    }

    private void shutdownStreamHandlers() {
        if (transactionStreamHandler != null) {
            transactionStreamHandler.shutdown();
        }
        if (balanceStreamHandler != null) {
            balanceStreamHandler.shutdown();
        }
    }
}
