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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class OrderApplicationServiceTest {

    private Map<UUID, Order> orders;
    private List<OrderExecution> executions;
    private Map<String, StockSnapshot> snapshots;
    private Map<String, BigDecimal> liveQuotes;
    private List<String> outboxTopics;
    private OrderApplicationService service;

    @BeforeEach
    void setUp() {
        orders = new HashMap<>();
        executions = new ArrayList<>();
        snapshots = new HashMap<>();
        liveQuotes = new HashMap<>();
        outboxTopics = new ArrayList<>();

        OrderRepositoryPort orderRepo = new OrderRepositoryPort() {
            @Override
            public Order save(Order order) {
                orders.put(order.getId(), order);
                return order;
            }

            @Override
            public Optional<Order> findById(UUID id) {
                return Optional.ofNullable(orders.get(id));
            }

            @Override
            public Optional<Order> findByUserIdAndIdempotencyKey(UUID userId, String key) {
                return orders.values().stream()
                        .filter(o -> o.getUserId().equals(userId) && key.equals(o.getIdempotencyKey()))
                        .findFirst();
            }

            @Override
            public List<Order> findByUserIdOrderByCreatedAtDesc(UUID userId) {
                return orders.values().stream()
                        .filter(o -> o.getUserId().equals(userId))
                        .sorted(Comparator.comparing(Order::getCreatedAt).reversed())
                        .toList();
            }

            @Override
            public List<Order> findOpenLimitOrders() {
                return orders.values().stream()
                        .filter(o -> o.getStatus() == Order.Status.OPEN && o.getOrderType() == Order.OrderType.LIMIT)
                        .toList();
            }
        };

        OrderExecutionRepositoryPort execRepo = new OrderExecutionRepositoryPort() {
            @Override
            public OrderExecution save(OrderExecution execution) {
                executions.add(execution);
                return execution;
            }

            @Override
            public List<OrderExecution> findByOrderId(UUID orderId) {
                return executions.stream().filter(e -> e.orderId().equals(orderId)).toList();
            }
        };

        IdempotencyPort idempotency = new IdempotencyPort() {
            private final Map<String, UUID> map = new HashMap<>();
            private final Set<String> keys = new HashSet<>();

            @Override
            public boolean tryReserve(UUID userId, String key) {
                return keys.add(userId + ":" + key);
            }

            @Override
            public void storeOrderId(UUID userId, String key, UUID orderId) {
                map.put(userId + ":" + key, orderId);
            }

            @Override
            public Optional<UUID> getOrderId(UUID userId, String key) {
                return Optional.ofNullable(map.get(userId + ":" + key));
            }

            @Override
            public void release(UUID userId, String key) {
                keys.remove(userId + ":" + key);
            }
        };

        StockSnapshotCachePort snapshotCache = new StockSnapshotCachePort() {
            @Override
            public Optional<StockSnapshot> getSnapshot(String symbol) {
                return Optional.ofNullable(snapshots.get(symbol));
            }

            @Override
            public Optional<BigDecimal> getLiveQuotePrice(String symbol) {
                return Optional.ofNullable(liveQuotes.get(symbol))
                        .or(() -> Optional.ofNullable(snapshots.get(symbol)).map(StockSnapshot::lastPrice));
            }
        };

        MarketDataClientPort marketDataClient = symbol -> {
            throw new IllegalStateException("Unexpected REST fallback for " + symbol);
        };

        PinVerificationClientPort pinClient = (bearerToken, pin) -> {};

        OutboxEventPort outbox = new OutboxEventPort() {
            private final Set<String> seen = new HashSet<>();

            @Override
            public boolean markEventProcessed(String eventId) {
                return seen.add(eventId);
            }

            @Override
            public void enqueue(String topic, String aggregateKey, Object payload) {
                outboxTopics.add(topic);
            }
        };

        service = new OrderApplicationService(
                orderRepo, execRepo, idempotency,
                snapshotCache, marketDataClient, pinClient, outbox,
                new BigDecimal("0.0015"), new BigDecimal("0.07")
        );
    }

    @Test
    void rejectsHaltedStockFromRedisWithoutPublishingKafkaEvent() {
        UUID userId = UUID.randomUUID();
        snapshots.put("ADVANC", new StockSnapshot("ADVANC", "SET", "THB", new BigDecimal("274.0000"), "HALT", false, List.of("H")));

        Order result = service.placeOrder(new OrderUseCase.PlaceOrderCommand(
                userId, "token", "idem-1", "ADVANC", Order.Side.BUY, Order.OrderType.MARKET,
                AccountType.CASH_BALANCE, new BigDecimal("100"), null, null, "123456"
        ));

        assertEquals(Order.Status.REJECTED, result.getStatus());
        assertEquals("STOCK_HALTED", result.getRejectReason());
        assertEquals(List.of("H"), result.getAppliedSigns());
        assertTrue(outboxTopics.isEmpty());
    }

    @Test
    void rejectsSetOrderWhenQuantityNotMultipleOf100() {
        snapshots.put("PTT", new StockSnapshot("PTT", "SET", "THB", new BigDecimal("38.0000"), "ACTIVE", false, List.of()));

        OrderDomainException ex = assertThrows(OrderDomainException.class, () ->
                service.placeOrder(new OrderUseCase.PlaceOrderCommand(
                        UUID.randomUUID(), "token", "idem-lot", "PTT", Order.Side.BUY, Order.OrderType.MARKET,
                        AccountType.CASH_BALANCE, new BigDecimal("50"), null, null, "123456"
                )));
        assertEquals("INVALID_BOARD_LOT", ex.getCode());
    }

    @Test
    void calculatesFractionalSharesForUsAmountUsdOrder() {
        snapshots.put("AAPL", new StockSnapshot("AAPL", "US", "USD", new BigDecimal("300.0000"), "ACTIVE", false, List.of()));

        Order result = service.placeOrder(new OrderUseCase.PlaceOrderCommand(
                UUID.randomUUID(), "token", "idem-frac", "AAPL", Order.Side.BUY, Order.OrderType.MARKET,
                AccountType.CASH_BALANCE, null, new BigDecimal("100.00"), null, "123456"
        ));

        assertEquals(new BigDecimal("0.33333333"), result.getQuantity());
        assertEquals("US", result.getMarket());
        assertEquals("USD", result.getCurrency());
        assertEquals(new BigDecimal("100.0000"), result.getRequestedAmount());
    }

    @Test
    void rejectsCashBalanceOnlyStockWhenAccountTypeIsMargin() {
        snapshots.put("KBANK", new StockSnapshot("KBANK", "SET", "THB", new BigDecimal("152.0000"), "ACTIVE", true, List.of("T1", "C")));

        Order result = service.placeOrder(new OrderUseCase.PlaceOrderCommand(
                UUID.randomUUID(), "token", "idem-2", "KBANK", Order.Side.BUY, Order.OrderType.MARKET,
                AccountType.MARGIN, new BigDecimal("100"), null, null, "123456"
        ));

        assertEquals(Order.Status.REJECTED, result.getStatus());
        assertEquals("CASH_BALANCE_REQUIRED", result.getRejectReason());
        assertEquals(List.of("T1", "C"), result.getAppliedSigns());
        assertTrue(outboxTopics.isEmpty());
    }

    @Test
    void limitBuyStaysOpenWhenPriceAboveLimitAndMatchesWhenPriceDrops() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Order pending = new Order(
                orderId, userId, "PTT", "SET", "THB", null, Order.Side.BUY, Order.OrderType.LIMIT,
                AccountType.CASH_BALANCE, new BigDecimal("100"), BigDecimal.ZERO, new BigDecimal("35.0000"),
                new BigDecimal("35.0000"), null, new BigDecimal("5.2500"),
                new BigDecimal("3505.2500"), "idem-limit-1", List.of(),
                Order.Status.PENDING, null, 0L, Instant.now(), Instant.now()
        );
        orders.put(orderId, pending);
        snapshots.put("PTT", new StockSnapshot("PTT", "SET", "THB", new BigDecimal("38.0000"), "ACTIVE", false, List.of()));
        liveQuotes.put("PTT", new BigDecimal("38.0000"));

        service.handleReservationSucceeded("evt-res-1", orderId);
        assertEquals(Order.Status.OPEN, orders.get(orderId).getStatus());
        assertFalse(service.tryMatchLimitOrder(orderId));
        assertTrue(executions.isEmpty());

        // Market drops below limit -> auto match at better market price (34.50)
        liveQuotes.put("PTT", new BigDecimal("34.5000"));
        assertTrue(service.tryMatchLimitOrder(orderId));
        Order matched = orders.get(orderId);
        assertEquals(Order.Status.MATCHED, matched.getStatus());
        assertEquals(new BigDecimal("34.5000"), matched.getExecutedPrice());
        assertEquals(1, executions.size());
        assertEquals(List.of("order.matched"), outboxTopics);
    }

    @Test
    void limitSellMatchesWhenMarketPriceReachesOrExceedsLimit() {
        UUID orderId = UUID.randomUUID();
        Order open = new Order(
                orderId, UUID.randomUUID(), "AAPL", "US", "USD", null, Order.Side.SELL, Order.OrderType.LIMIT,
                AccountType.CASH_BALANCE, new BigDecimal("2.5"), BigDecimal.ZERO, new BigDecimal("220.0000"),
                new BigDecimal("220.0000"), null, new BigDecimal("0.8250"),
                new BigDecimal("550.0000"), "idem-limit-sell", List.of(),
                Order.Status.OPEN, null, 1L, Instant.now(), Instant.now()
        );
        orders.put(orderId, open);
        snapshots.put("AAPL", new StockSnapshot("AAPL", "US", "USD", new BigDecimal("215.0000"), "ACTIVE", false, List.of()));
        liveQuotes.put("AAPL", new BigDecimal("219.9900"));
        assertFalse(service.tryMatchLimitOrder(orderId));

        liveQuotes.put("AAPL", new BigDecimal("221.0000"));
        assertTrue(service.tryMatchLimitOrder(orderId));
        assertEquals(Order.Status.MATCHED, orders.get(orderId).getStatus());
        assertEquals(new BigDecimal("221.0000"), orders.get(orderId).getExecutedPrice());
    }

    @Test
    void cancelOrderRejectsOtherUserWithForbiddenAndRejectsMatchedOrder() {
        UUID ownerId = UUID.randomUUID();
        UUID intruderId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        Order open = new Order(
                orderId, ownerId, "PTT", "SET", "THB", null, Order.Side.BUY, Order.OrderType.LIMIT,
                AccountType.CASH_BALANCE, new BigDecimal("100"), BigDecimal.ZERO, new BigDecimal("35.0000"),
                new BigDecimal("35.0000"), null, new BigDecimal("5.2500"),
                new BigDecimal("3505.2500"), "idem-cancel", List.of(),
                Order.Status.OPEN, null, 0L, Instant.now(), Instant.now()
        );
        orders.put(orderId, open);

        OrderDomainException forbidden = assertThrows(OrderDomainException.class, () ->
                service.cancelOrder(intruderId, orderId));
        assertEquals("FORBIDDEN", forbidden.getCode());
        assertEquals(Order.Status.OPEN, orders.get(orderId).getStatus());

        Order cancelled = service.cancelOrder(ownerId, orderId);
        assertEquals(Order.Status.CANCELLED, cancelled.getStatus());
        assertEquals(List.of("order.cancelled"), outboxTopics);

        OrderDomainException alreadyCancelled = assertThrows(OrderDomainException.class, () ->
                service.cancelOrder(ownerId, orderId));
        assertEquals("CANNOT_CANCEL", alreadyCancelled.getCode());
    }
}
