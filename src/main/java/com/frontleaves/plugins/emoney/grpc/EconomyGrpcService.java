package com.frontleaves.plugins.emoney.grpc;

import com.frontleaves.plugins.emoney.grpc.generated.RecordTransactionRequest;
import com.frontleaves.plugins.emoney.grpc.generated.TransactionType;
import com.frontleaves.plugins.emoney.util.AmountConverter;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * 经济系统 gRPC 服务门面，提供交易流水上报的便捷方法。
 * <p>
 * 内部委托 {@link TransactionStreamHandler} 通过 Client Stream 发送交易记录，
 * 所有方法均为 fire-and-forget 语义（流断开时静默丢弃，不抛出异常）。
 * <p>
 * 注意：本类不持有 gRPC 通道引用，仅依赖 {@link TransactionStreamHandler} 完成实际发送。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
public class EconomyGrpcService {

    private final TransactionStreamHandler transactionStreamHandler;

    /**
     * 构造经济系统 gRPC 服务门面。
     *
     * @param transactionStreamHandler 交易流处理器，负责实际的消息发送
     */
    public EconomyGrpcService(@NotNull TransactionStreamHandler transactionStreamHandler) {
        this.transactionStreamHandler = transactionStreamHandler;
    }

    /**
     * 上报玩家转账交易流水。
     * <p>
     * 构造 {@link TransactionType#TRANSACTION_TYPE_TRANSFER} 类型的请求并委托发送。
     * 幂等键格式：{@code emoney:pay:<targetUUID>:<timestamp>}。
     * <p>
     * 此方法为 fire-and-forget，不会阻塞等待响应，也不会在发送失败时抛出异常。
     *
     * @param sender    转账发起玩家
     * @param target    转账目标玩家
     * @param amountYuan 转账金额（元），将自动转换为分
     */
    public void reportTransfer(@NotNull Player sender, @NotNull OfflinePlayer target, double amountYuan) {
        try {
            long amountFen = AmountConverter.yuanToFen(amountYuan);
            String idempotencyKey = "emoney:pay:" + target.getUniqueId().toString() + ":" + System.currentTimeMillis();

            RecordTransactionRequest request = RecordTransactionRequest.newBuilder()
                    .setPlayerUuid(sender.getUniqueId().toString())
                    .setPlayerName(sender.getName())
                    .setAmount(amountFen)
                    .setType(TransactionType.TRANSACTION_TYPE_TRANSFER)
                    .setCounterpartyUuid(target.getUniqueId().toString())
                    .setCounterpartyName(target.getName())
                    .setComment("")
                    .setIdempotencyKey(idempotencyKey)
                    .setTimestamp(System.currentTimeMillis())
                    .build();

            transactionStreamHandler.reportTransaction(request);
        } catch (Exception ignored) {
            // fire-and-forget: 静默丢弃所有异常，避免影响主业务流程
        }
    }

    /**
     * 上报管理员操作交易流水。
     * <p>
     * 构造 {@link TransactionType#TRANSACTION_TYPE_ADMIN} 类型的请求并委托发送。
     * 幂等键格式：{@code emoney:<opType>:<targetUUID>:<timestamp>}。
     * <p>
     * 此方法为 fire-and-forget，不会阻塞等待响应，也不会在发送失败时抛出异常。
     *
     * @param operator   操作执行者（玩家或控制台）
     * @param target     操作目标玩家
     * @param amountYuan 操作金额（元），将自动转换为分；正值表示增加，负值表示扣减
     * @param opType     操作类型标识（如 {@code "set"}、{@code "add"}、{@code "remove"}）
     */
    public void reportAdminOp(@NotNull CommandSender operator, @NotNull OfflinePlayer target, double amountYuan, @NotNull String opType) {
        try {
            long amountFen = AmountConverter.yuanToFen(amountYuan);
            String operatorUuid;
            if (operator instanceof ConsoleCommandSender) {
                operatorUuid = "CONSOLE";
            } else if (operator instanceof Player) {
                operatorUuid = ((Player) operator).getUniqueId().toString();
            } else {
                operatorUuid = "UNKNOWN";
            }
            String idempotencyKey = "emoney:" + opType + ":" + target.getUniqueId().toString() + ":" + System.currentTimeMillis();

            RecordTransactionRequest request = RecordTransactionRequest.newBuilder()
                    .setPlayerUuid(target.getUniqueId().toString())
                    .setPlayerName(target.getName())
                    .setAmount(amountFen)
                    .setType(TransactionType.TRANSACTION_TYPE_ADMIN)
                    .setOperatorUuid(operatorUuid)
                    .setOperatorName(operator.getName())
                    .setComment("")
                    .setIdempotencyKey(idempotencyKey)
                    .setTimestamp(System.currentTimeMillis())
                    .build();

            transactionStreamHandler.reportTransaction(request);
        } catch (Exception ignored) {
            // fire-and-forget: 静默丢弃所有异常，避免影响主业务流程
        }
    }
}
