package com.stockapp.order.application.service;

import com.stockapp.order.application.port.in.OrderUseCase;
import com.stockapp.order.application.port.out.*;
import com.stockapp.order.domain.model.AccountType;
import com.stockapp.order.domain.model.Order;
import com.stockapp.order.domain.model.OrderExecution;
import com.stockapp.order.domain.model.StockSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderApplicationServiceTest {

    @Mock private OrderRepositoryPort orderRepository;
    @Mock private OrderExecutionRepositoryPort executionRepository;
    @Mock private IdempotencyPort idempotency;
    @Mock private StockSnapshotCachePort snapshotCache;
    @Mock private MarketDataClientPort marketDataClient;
    @Mock private PinVerificationClientPort pinVerificationClient;
    @Mock private OutboxEventPort outbox;

    private OrderApplicationService service;

    @BeforeEach
    void setUp() {
        service = new OrderApplicationService(
                orderRepository, executionRepository, idempotency,
                snapshotCache, marketDataClient, pinVerificationClient, outbox,
                new BigDecimal("0.0015"), new BigDecimal("0.07")
        );
    }

    @Test
    void rejectsHaltedStockFromRedisWithoutPublishingKafkaEvent() {
        UUID userId = UUID.randomUUID();
        when(idempotency.tryReserve(eq(userId), any())).thenReturn(true);
        when(snapshotCache.getSnapshot("ADVANC")).thenReturn(Optional.of(
                new StockSnapshot("ADVANC", new BigDecimal("274.0000"), "HALT", false, List.of("H"))
        ));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order result = service.placeOrder(new OrderUseCase.PlaceOrderCommand(
                userId, "token", "idem-1", "ADVANC", Order.Side.BUY, Order.OrderType.MARKET,
                AccountType.CASH_BALANCE, new BigDecimal("10"), null, "123456"
        ));

        assertEquals(Order.Status.REJECTED, result.getStatus());
        assertEquals("STOCK_HALTED", result.getRejectReason());
        assertEquals(List.of("H"), result.getAppliedSigns());
        verifyNoInteractions(marketDataClient);
        verify(outbox, never()).enqueue(any(), any(), any());
    }

    @Test
    void rejectsCashBalanceOnlyStockWhenAccountTypeIsMargin() {
        UUID userId = UUID.randomUUID();
        when(idempotency.tryReserve(eq(userId), any())).thenReturn(true);
        when(snapshotCache.getSnapshot("KBANK")).thenReturn(Optional.of(
                new StockSnapshot("KBANK", new BigDecimal("152.0000"), "ACTIVE", true, List.of("T1", "C"))
        ));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order result = service.placeOrder(new OrderUseCase.PlaceOrderCommand(
                userId, "token", "idem-2", "KBANK", Order.Side.BUY, Order.OrderType.MARKET,
                AccountType.MARGIN, new BigDecimal("5"), null, "123456"
        ));

        assertEquals(Order.Status.REJECTED, result.getStatus());
        assertEquals("CASH_BALANCE_REQUIRED", result.getRejectReason());
        assertEquals(List.of("T1", "C"), result.getAppliedSigns());
        verify(outbox, never()).enqueue(any(), any(), any());
    }

    @Test
    void fallsBackToMarketDataClientOnRedisMissAndSnapshotsSigns() {
        UUID userId = UUID.randomUUID();
        when(idempotency.tryReserve(eq(userId), any())).thenReturn(true);
        when(snapshotCache.getSnapshot("DELTA")).thenReturn(Optional.empty());
        when(marketDataClient.getStockSnapshot("DELTA")).thenReturn(
                new StockSnapshot("DELTA", new BigDecimal("118.5000"), "ACTIVE", false, List.of("XD"))
        );
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order result = service.placeOrder(new OrderUseCase.PlaceOrderCommand(
                userId, "token", "idem-3", "DELTA", Order.Side.BUY, Order.OrderType.MARKET,
                AccountType.CASH_BALANCE, new BigDecimal("2"), null, "123456"
        ));

        assertEquals(Order.Status.PENDING, result.getStatus());
        assertEquals(List.of("XD"), result.getAppliedSigns());
        verify(marketDataClient, times(1)).getStockSnapshot("DELTA");
        verify(outbox, times(1)).enqueue(eq("order.created"), eq(result.getId().toString()), any());
    }

    @Test
    void recordsOrderExecutionWithFeeAndVatOnMatch() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Order pending = new Order(
                orderId, userId, "AAPL", Order.Side.BUY, Order.OrderType.MARKET,
                AccountType.CASH_BALANCE, new BigDecimal("10.0000"), null,
                new BigDecimal("200.0000"), null, new BigDecimal("3.0000"),
                new BigDecimal("2003.0000"), "idem-4", List.of(),
                Order.Status.PENDING, null, 0L, Instant.now(), Instant.now()
        );
        when(outbox.markEventProcessed("evt-1")).thenReturn(true);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(pending));
        when(snapshotCache.getSnapshot("AAPL")).thenReturn(Optional.of(
                new StockSnapshot("AAPL", new BigDecimal("200.0000"), "ACTIVE", false, List.of())
        ));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        service.handleReservationSucceeded("evt-1", orderId);

        ArgumentCaptor<OrderExecution> execCaptor = ArgumentCaptor.forClass(OrderExecution.class);
        verify(executionRepository).save(execCaptor.capture());
        OrderExecution exec = execCaptor.getValue();
        // 10 * 200 = 2000; fee = 2000 * 0.0015 = 3.0000; vat = 3.0000 * 0.07 = 0.2100
        assertEquals(new BigDecimal("3.0000"), exec.feeAmount());
        assertEquals(new BigDecimal("0.2100"), exec.vatAmount());
        assertEquals(Order.Status.MATCHED, pending.getStatus());
    }
}
