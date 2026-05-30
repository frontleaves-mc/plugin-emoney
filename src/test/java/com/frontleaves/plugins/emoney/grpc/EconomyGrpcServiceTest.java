package com.frontleaves.plugins.emoney.grpc;

import com.frontleaves.plugins.emoney.grpc.generated.RecordTransactionRequest;
import com.frontleaves.plugins.emoney.grpc.generated.TransactionType;
import com.frontleaves.plugins.emoney.util.AmountConverter;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link EconomyGrpcService} 的集成测试
 * <p>
 * 验证交易流水请求的原生消息构造逻辑，确保所有 proto 字段（含金额转换、幂等键格式）正确填充。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EconomyGrpcService 交易流水上报测试")
class EconomyGrpcServiceTest {

    @Mock
    TransactionStreamHandler transactionStreamHandler;

    @Mock
    Player sender;

    @Mock
    OfflinePlayer target;

    @Mock
    Player operator;

    @InjectMocks
    EconomyGrpcService economyGrpcService;

    @Test
    @DisplayName("reportTransfer 构造正确的 TRANSFER 类型请求并包含所有字段")
    void reportTransfer_constructsCorrectTransferRequest() {
        UUID senderUuid = UUID.randomUUID();
        UUID targetUuid = UUID.randomUUID();
        when(sender.getUniqueId()).thenReturn(senderUuid);
        when(sender.getName()).thenReturn("SenderPlayer");
        when(target.getUniqueId()).thenReturn(targetUuid);
        when(target.getName()).thenReturn("TargetPlayer");

        double amount = 100.50;
        economyGrpcService.reportTransfer(sender, target, amount);

        ArgumentCaptor<RecordTransactionRequest> captor = ArgumentCaptor.forClass(RecordTransactionRequest.class);
        verify(transactionStreamHandler).reportTransaction(captor.capture());

        RecordTransactionRequest request = captor.getValue();
        assertEquals(senderUuid.toString(), request.getPlayerUuid());
        assertEquals("SenderPlayer", request.getPlayerName());
        assertEquals(AmountConverter.yuanToFen(amount), request.getAmount());
        assertEquals(TransactionType.TRANSACTION_TYPE_TRANSFER, request.getType());
        assertTrue(request.hasCounterpartyUuid());
        assertEquals(targetUuid.toString(), request.getCounterpartyUuid());
        assertTrue(request.hasCounterpartyName());
        assertEquals("TargetPlayer", request.getCounterpartyName());
        assertTrue(request.getIdempotencyKey().startsWith("emoney:pay:" + targetUuid + ":"));
        assertTrue(request.getTimestamp() > 0);
    }

    @Test
    @DisplayName("reportAdminOp 构造正确的 ADMIN 类型请求并包含操作员字段")
    void reportAdminOp_constructsCorrectAdminRequest() {
        UUID targetUuid = UUID.randomUUID();
        UUID operatorUuid = UUID.randomUUID();
        when(target.getUniqueId()).thenReturn(targetUuid);
        when(target.getName()).thenReturn("TargetPlayer");
        when(operator.getUniqueId()).thenReturn(operatorUuid);
        when(operator.getName()).thenReturn("OperatorPlayer");

        double amount = 50.25;
        economyGrpcService.reportAdminOp(operator, target, amount, "set");

        ArgumentCaptor<RecordTransactionRequest> captor = ArgumentCaptor.forClass(RecordTransactionRequest.class);
        verify(transactionStreamHandler).reportTransaction(captor.capture());

        RecordTransactionRequest request = captor.getValue();
        assertEquals(targetUuid.toString(), request.getPlayerUuid());
        assertEquals("TargetPlayer", request.getPlayerName());
        assertEquals(AmountConverter.yuanToFen(amount), request.getAmount());
        assertEquals(TransactionType.TRANSACTION_TYPE_ADMIN, request.getType());
        assertTrue(request.hasOperatorUuid());
        assertEquals(operatorUuid.toString(), request.getOperatorUuid());
        assertTrue(request.hasOperatorName());
        assertEquals("OperatorPlayer", request.getOperatorName());
        assertTrue(request.getIdempotencyKey().startsWith("emoney:set:" + targetUuid + ":"));
        assertTrue(request.getTimestamp() > 0);
    }

    @Test
    @DisplayName("reportAdminOp 使用 remove 操作时 idempotency_key 包含正确的 opType")
    void reportAdminOp_withRemoveOperation_usesCorrectOpType() {
        UUID targetUuid = UUID.randomUUID();
        UUID operatorUuid = UUID.randomUUID();
        when(target.getUniqueId()).thenReturn(targetUuid);
        when(target.getName()).thenReturn("TargetPlayer");
        when(operator.getUniqueId()).thenReturn(operatorUuid);
        when(operator.getName()).thenReturn("OperatorPlayer");

        economyGrpcService.reportAdminOp(operator, target, 30.0, "remove");

        ArgumentCaptor<RecordTransactionRequest> captor = ArgumentCaptor.forClass(RecordTransactionRequest.class);
        verify(transactionStreamHandler).reportTransaction(captor.capture());

        RecordTransactionRequest request = captor.getValue();
        assertTrue(request.getIdempotencyKey().startsWith("emoney:remove:" + targetUuid + ":"));
    }
}
