package com.stockapp.order.application.service;

import com.stockapp.order.application.port.in.OrderUseCase;
import com.stockapp.order.application.port.out.*;
import com.stockapp.order.domain.exception.OrderDomainException;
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
                new StockSnapshot("ADVANC", "SET", "THB", new BigDecimal("274.0000"), "HALT", false, List.of("H"))
        ));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order result = service.placeOrder(new OrderUseCase.PlaceOrderCommand(
                userId, "token", "idem-1", "ADVANC", Order.Side.BUY, Order.OrderType.MARKET,
                AccountType.CASH_BALANCE, new BigDecimal("100"), null, null, "123456"
        ));

        assertEquals(Order.Status.REJECTED, result.getStatus());
        assertEquals("STOCK_HALTED", result.getRejectReason());
        assertEquals(List.of("H"), result.getAppliedSigns());
        assertEquals("THB", result.getCurrency());
        verifyNoInteractions(marketDataClient);
        verify(outbox, never()).enqueue(any(), any(), any());
    }

    @Test
    void rejectsSetOrderWhenQuantityNotMultipleOf100() {
        UUID userId = UUID.randomUUID();
        when(idempotency.tryReserve(eq(userId), any())).thenReturn(true);
        when(snapshotCache.getSnapshot("PTT")).thenReturn(Optional.of(
                new StockSnapshot("PTT", "SET", "THB", new BigDecimal("38.0000"), "ACTIVE", false, List.of())
        ));

        OrderDomainException ex = assertThrows(OrderDomainException.class, () ->
                service.placeOrder(new OrderUseCase.PlaceOrderCommand(
                        userId, "token", "idem-lot", "PTT", Order.Side.BUY, Order.OrderType.MARKET,
                        AccountType.CASH_BALANCE, new BigDecimal("50"), null, null, "123456"
                )));
        assertEquals("INVALID_BOARD_LOT", ex.getCode());
    }

    @Test
    void calculatesFractionalSharesForUsAmountUsdOrder() {
        UUID userId = UUID.randomUUID();
        when(idempotency.tryReserve(eq(userId), any())).thenReturn(true);
        when(snapshotCache.getSnapshot("AAPL")).thenReturn(Optional.of(
                new StockSnapshot("AAPL", "US", "USD", new BigDecimal("300.0000"), "ACTIVE", false, List.of())
        ));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order result = service.placeOrder(new OrderUseCase.PlaceOrderCommand(
                userId, "token", "idem-frac", "AAPL", Order.Side.BUY, Order.OrderType.MARKET,
                AccountType.CASH_BALANCE, null, new BigDecimal("100.00"), null, "123456"
        ));

        // 100 / 300 = 0.33333333 (scale 8, RoundingMode.DOWN)
        assertEquals(new BigDecimal("0.33333333"), result.getQuantity());
        assertEquals("US", result.getMarket());
        assertEquals("USD", result.getCurrency());
        assertEquals(new BigDecimal("100.0000"), result.getRequestedAmount());
    }

    @Test
    void rejectsCashBalanceOnlyStockWhenAccountTypeIsMargin() {
        UUID userId = UUID.randomUUID();
        when(idempotency.tryReserve(eq(userId), any())).thenReturn(true);
        when(snapshotCache.getSnapshot("KBANK")).thenReturn(Optional.of(
                new StockSnapshot("KBANK", "SET", "THB", new BigDecimal("152.0000"), "ACTIVE", true, List.of("T1", "C"))
        ));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order result = service.placeOrder(new OrderUseCase.PlaceOrderCommand(
                userId, "token", "idem-2", "KBANK", Order.Side.BUY, Order.OrderType.MARKET,
                AccountType.MARGIN, new BigDecimal("100"), null, null, "123456"
        ));

        assertEquals(Order.Status.REJECTED, result.getStatus());
        assertEquals("CASH_BALANCE_REQUIRED", result.getRejectReason());
        assertEquals(List.of("T1", "C"), result.getAppliedSigns());
        verify(outbox, never()).enqueue(any(), any(), any());
    }

    @Test
    void recordsOrderExecutionWithFeeAndVatOnMatch() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Order pending = new Order(
                orderId, userId, "AAPL", "US", "USD", null, Order.Side.BUY, Order.OrderType.MARKET,
                AccountType.CASH_BALANCE, new BigDecimal("10.00000000"), BigDecimal.ZERO, null,
                new BigDecimal("200.0000"), null, new BigDecimal("3.0000"),
                new BigDecimal("2003.0000"), "idem-4", List.of(),
                Order.Status.PENDING, null, 0L, Instant.now(), Instant.now()
        );
        when(outbox.markEventProcessed("evt-1")).thenReturn(true);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(pending));
        when(snapshotCache.getSnapshot("AAPL")).thenReturn(Optional.of(
                new StockSnapshot("AAPL", "US", "USD", new BigDecimal("200.0000"), "ACTIVE", false, List.of())
        ));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        service.handleReservationSucceeded("evt-1", orderId);

        ArgumentCaptor<OrderExecution> execCaptor = ArgumentCaptor.forClass(OrderExecution.class);
        verify(executionRepository).save(execCaptor.capture());
        OrderExecution exec = execCaptor.getValue();
        assertEquals(new BigDecimal("3.0000"), exec.feeAmount());
        assertEquals(new BigDecimal("0.2100"), exec.vatAmount());
        assertEquals(Order.Status.MATCHED, pending.getStatus());
        assertEquals(new BigDecimal("10.00000000"), pending.getFilledQuantity());
    }
}
