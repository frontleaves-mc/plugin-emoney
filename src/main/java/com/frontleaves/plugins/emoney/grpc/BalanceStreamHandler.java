package com.frontleaves.plugins.emoney.grpc;

import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.emoney.grpc.generated.BalanceQuery;
import com.frontleaves.plugins.emoney.grpc.generated.BalanceResult;
import com.frontleaves.plugins.emoney.grpc.generated.TransactionLogServiceGrpc;
import com.frontleaves.plugins.emoney.services.EconomyService;
import com.frontleaves.plugins.emoney.util.AmountConverter;
import com.frontleaves.plugins.lib.FrontleavesLib;
import com.frontleaves.plugins.lib.grpc.BidiStreamHandler;
import io.grpc.ManagedChannel;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * 余额查询双向流处理器。
 * <p>
 * 包装 {@link BidiStreamHandler}，通过 gRPC 双向流接收 Go 服务端发来的余额查询请求，
 * 在 Bukkit 主线程查询 Vault 经济系统，并将查询结果返回给 Go 服务端。
 * <p>
 * 注意：{@link BidiStreamHandler} 为 final 类，不可继承，因此采用工厂方法 + 回调的包装模式。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
public class BalanceStreamHandler {

    private final JavaPlugin plugin;
    private final EconomyService economyService;
    private final EmoneyConfig config;
    private final BidiStreamHandler<BalanceResult, BalanceQuery> handler;
    private final Logger logger;

    /**
     * 构造余额流处理器。
     *
     * @param plugin         插件实例，用于调度主线程任务
     * @param channel        gRPC 通信通道
     * @param economyService 经济服务，用于查询玩家余额；若为 null 则返回 Vault 未连接错误
     * @param config         插件配置，用于获取默认货币类型
     */
    public BalanceStreamHandler(
            @NotNull JavaPlugin plugin,
            @NotNull ManagedChannel channel,
            EconomyService economyService,
            @NotNull EmoneyConfig config
    ) {
        this.plugin = plugin;
        this.economyService = economyService;
        this.config = config;
        this.logger = plugin.getLogger();

        this.handler = FrontleavesLib.getInstance()
                .get()
                .createBidiStreamHandler(
                        plugin,
                        channel,
                        "emoney-balance",
                        obs -> TransactionLogServiceGrpc.newStub(channel).balanceStream(obs),
                        "BalanceStream"
                );

        this.handler.onMessage(this::handleBalanceQuery);
    }

    /**
     * 启动双向流连接。
     */
    public void start() {
        handler.start();
    }

    /**
     * 关闭双向流连接。
     */
    public void shutdown() {
        handler.shutdown();
    }

    /**
     * 处理 Go 服务端发来的余额查询请求。
     * <p>
     * 将 Vault 余额查询操作委托至 Bukkit 主线程执行，避免在 gRPC Netty 线程中调用 Bukkit API。
     * 若解析玩家 UUID 失败，直接在当前线程构造错误响应并返回。
     *
     * @param query 余额查询请求
     */
    private void handleBalanceQuery(@NotNull BalanceQuery query) {
        final UUID uuid;
        try {
            uuid = UUID.fromString(query.getPlayerUuid());
        } catch (IllegalArgumentException e) {
            logger.warning("[BalanceStream] 收到无效的玩家 UUID: " + query.getPlayerUuid());
            BalanceResult errorResult = buildErrorResult(query, "无效的玩家 UUID");
            handler.sendMessage(errorResult);
            return;
        }

        Bukkit.getScheduler().runTask(plugin, () -> {
            try {
                OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);

                if (economyService == null) {
                    handler.sendMessage(buildErrorResult(query, "Vault 未连接"));
                    return;
                }

                if (!player.isOnline() && !player.hasPlayedBefore()) {
                    handler.sendMessage(buildErrorResult(query, "玩家不在线"));
                    return;
                }

                double balance = economyService.getBalance(player);
                long fen = AmountConverter.yuanToFen(balance);

                BalanceResult result = BalanceResult.newBuilder()
                        .setRequestId(query.getRequestId())
                        .setPlayerUuid(query.getPlayerUuid())
                        .setBalance(fen)
                        .setCurrency(config.getDefaultCurrency())
                        .setSuccess(true)
                        .build();

                handler.sendMessage(result);
            } catch (Exception e) {
                logger.log(java.util.logging.Level.WARNING, "[BalanceStream] 处理余额查询时发生异常", e);
                handler.sendMessage(buildErrorResult(query, "内部错误: " + e.getMessage()));
            }
        });
    }

    /**
     * 构造错误响应。
     *
     * @param query         原始查询请求
     * @param errorMessage  错误信息
     * @return 构建完成的错误响应
     */
    @NotNull
    private BalanceResult buildErrorResult(@NotNull BalanceQuery query, @NotNull String errorMessage) {
        return BalanceResult.newBuilder()
                .setRequestId(query.getRequestId())
                .setPlayerUuid(query.getPlayerUuid())
                .setBalance(0)
                .setCurrency(config.getDefaultCurrency())
                .setSuccess(false)
                .setErrorMessage(errorMessage)
                .build();
    }
}
