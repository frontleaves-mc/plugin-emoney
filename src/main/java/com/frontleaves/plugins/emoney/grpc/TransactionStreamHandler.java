package com.frontleaves.plugins.emoney.grpc;

import com.frontleaves.plugins.emoney.grpc.generated.RecordTransactionRequest;
import com.frontleaves.plugins.emoney.grpc.generated.RecordTransactionResponse;
import com.frontleaves.plugins.emoney.grpc.generated.TransactionLogServiceGrpc;
import com.frontleaves.plugins.lib.FrontleavesLib;
import com.frontleaves.plugins.lib.grpc.ClientStreamHandler;
import io.grpc.ManagedChannel;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/**
 * 交易流水客户端流处理器包装类。
 * <p>
 * 通过 frontleaves-lib 的工厂方法创建 {@link ClientStreamHandler} 实例，
 * 封装 Client Streaming 模式的交易流水上报能力。
 * 断开期间发送的消息静默丢弃，由 lib 内部提供指数退避重连。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
public class TransactionStreamHandler {

    private final ClientStreamHandler<RecordTransactionRequest, RecordTransactionResponse> handler;

    /**
     * 构造交易流水流处理器。
     * <p>
     * 通过 {@link FrontleavesLib#createClientStreamHandler} 工厂创建底层 handler，
     * 构造时仅存储依赖，需显式调用 {@link #start()} 启动流。
     *
     * @param plugin  Bukkit 插件实例
     * @param channel gRPC ManagedChannel
     */
    public TransactionStreamHandler(@NotNull JavaPlugin plugin, @NotNull ManagedChannel channel) {
        this.handler = FrontleavesLib.getInstance()
                .get()
                .createClientStreamHandler(
                        plugin,
                        channel,
                        "emoney-tx",
                        obs -> TransactionLogServiceGrpc.newStub(channel).recordTransactionStream(obs),
                        "TransactionStream"
                );
    }

    /**
     * 启动流连接。
     * <p>
     * 委托给底层 {@link ClientStreamHandler#start()}，幂等操作。
     */
    public void start() {
        this.handler.start();
    }

    /**
     * 上报一条交易流水。
     * <p>
     * 委托给底层 {@link ClientStreamHandler#sendMessage(Object)}。
     * 若流当前未连接，消息将被静默丢弃，不会抛出异常。
     *
     * @param request 交易流水请求
     */
    public void reportTransaction(@NotNull RecordTransactionRequest request) {
        this.handler.sendMessage(request);
    }

    /**
     * 关闭流连接并释放资源。
     * <p>
     * 委托给底层 {@link ClientStreamHandler#shutdown()}。
     * 调用后不再自动重连。
     */
    public void shutdown() {
        this.handler.shutdown();
    }

    /**
     * 查询流是否处于活跃状态。
     *
     * @return {@code true} 表示活跃
     */
    public boolean isActive() {
        return this.handler.isActive();
    }
}
