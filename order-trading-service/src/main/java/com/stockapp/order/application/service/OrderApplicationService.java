package com.stockapp.order.application.service;

import com.stockapp.order.application.port.in.OrderUseCase;
import com.stockapp.order.application.port.out.*;
import com.stockapp.order.domain.exception.OrderDomainException;
import com.stockapp.order.domain.model.AccountType;
import com.stockapp.order.domain.model.Order;
import com.stockapp.order.domain.model.OrderExecution;
import com.stockapp.order.domain.model.StockSnapshot;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Service
public class OrderApplicationService implements OrderUseCase {

    private static final BigDecimal SET_BOARD_LOT = new BigDecimal("100");

    private final OrderRepositoryPort orderRepository;
    private final OrderExecutionRepositoryPort executionRepository;
    private final IdempotencyPort idempotency;
    private final StockSnapshotCachePort snapshotCache;
    private final MarketDataClientPort marketDataClient;
    private final PinVerificationClientPort pinVerificationClient;
    private final OutboxEventPort outbox;
    private final BigDecimal feeRate;
    private final BigDecimal vatRate;

    public OrderApplicationService(OrderRepositoryPort orderRepository,
                                   OrderExecutionRepositoryPort executionRepository,
                                   IdempotencyPort idempotency,
                                   StockSnapshotCachePort snapshotCache,
                                   MarketDataClientPort marketDataClient,
                                   PinVerificationClientPort pinVerificationClient,
                                   OutboxEventPort outbox,
                                   @Value("${trading.fee-rate:0.0015}") BigDecimal feeRate,
                                   @Value("${trading.vat-rate:0.07}") BigDecimal vatRate) {
        this.orderRepository = orderRepository;
        this.executionRepository = executionRepository;
        this.idempotency = idempotency;
        this.snapshotCache = snapshotCache;
        this.marketDataClient = marketDataClient;
        this.pinVerificationClient = pinVerificationClient;
        this.outbox = outbox;
        this.feeRate = feeRate;
        this.vatRate = vatRate;
    }

    @Override
    @Transactional
    public Order placeOrder(PlaceOrderCommand cmd) {
        if (cmd.idempotencyKey() == null || cmd.idempotencyKey().isBlank()) {
            throw new OrderDomainException("MISSING_IDEMPOTENCY_KEY", "Idempotency-Key header is required");
        }
        if (cmd.orderType() == Order.OrderType.LIMIT &&
                (cmd.limitPrice() == null || cmd.limitPrice().compareTo(BigDecimal.ZERO) <= 0)) {
            throw new OrderDomainException("INVALID_LIMIT_PRICE", "Limit price is required for LIMIT orders");
        }

        // Idempotency check via Redis SETNX + DB fallback
        boolean reserved = idempotency.tryReserve(cmd.userId(), cmd.idempotencyKey());
        if (!reserved) {
            Optional<UUID> existingId = idempotency.getOrderId(cmd.userId(), cmd.idempotencyKey());
            if (existingId.isPresent()) {
                return orderRepository.findById(existingId.get())
                        .orElseThrow(() -> new OrderDomainException("DUPLICATE_ORDER", "Order already submitted"));
            }
            Optional<Order> existing = orderRepository.findByUserIdAndIdempotencyKey(cmd.userId(), cmd.idempotencyKey());
            if (existing.isPresent()) {
                return existing.get();
            }
            throw new OrderDomainException("DUPLICATE_ORDER", "Duplicate request is currently being processed");
        }

        try {
            // 1. Verify Trading PIN synchronously with auth-user-service
            pinVerificationClient.verifyPin(cmd.bearerToken(), cmd.tradingPin());

            // 2. Always fetch authoritative market snapshot (price, market, currency, signs) server-side from Redis
            String symbol = cmd.symbol().trim().toUpperCase(Locale.ROOT);
            StockSnapshot snapshot = snapshotCache.getSnapshot(symbol)
                    .orElseGet(() -> marketDataClient.getStockSnapshot(symbol));

            BigDecimal estPrice = cmd.orderType() == Order.OrderType.LIMIT ? cmd.limitPrice() : snapshot.lastPrice();
            if (estPrice.compareTo(BigDecimal.ZERO) <= 0) {
                throw new OrderDomainException("INVALID_PRICE", "Market price is unavailable for " + symbol);
            }

            // 3. Resolve quantity strictly by market rule:
            //    - SET: integer Board Lot multiple of 100
            //    - US: supports amountUsd -> fractional shares (scale 8, RoundingMode.DOWN)
            BigDecimal resolvedQuantity;
            BigDecimal requestedAmount = null;
            if (snapshot.isSetMarket()) {
                if (cmd.quantity() == null || cmd.quantity().compareTo(BigDecimal.ZERO) <= 0) {
                    throw new OrderDomainException("INVALID_QUANTITY", "Quantity is required for SET orders");
                }
                BigDecimal stripped = cmd.quantity().stripTrailingZeros();
                if (stripped.scale() > 0 || cmd.quantity().remainder(SET_BOARD_LOT).compareTo(BigDecimal.ZERO) != 0) {
                    throw new OrderDomainException("INVALID_BOARD_LOT",
                            "SET stock orders must be an integer multiple of 100 shares (Board Lot)");
                }
                resolvedQuantity = cmd.quantity().setScale(8, RoundingMode.DOWN);
            } else {
                if (cmd.amountUsd() != null && cmd.amountUsd().compareTo(BigDecimal.ZERO) > 0) {
                    requestedAmount = cmd.amountUsd().setScale(4, RoundingMode.HALF_UP);
                    resolvedQuantity = requestedAmount.divide(estPrice, 8, RoundingMode.DOWN);
                    if (resolvedQuantity.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new OrderDomainException("AMOUNT_TOO_SMALL", "USD amount is too small to buy any fractional share");
                    }
                } else if (cmd.quantity() != null && cmd.quantity().compareTo(BigDecimal.ZERO) > 0) {
                    resolvedQuantity = cmd.quantity().setScale(8, RoundingMode.DOWN);
                } else {
                    throw new OrderDomainException("INVALID_QUANTITY", "Provide amountUsd or quantity for US orders");
                }
            }

            AccountType accountType = cmd.accountType() == null ? AccountType.CASH_BALANCE : cmd.accountType();
            BigDecimal grossAmount = estPrice.multiply(resolvedQuantity).setScale(4, RoundingMode.HALF_UP);
            BigDecimal feeAmount = grossAmount.multiply(feeRate).setScale(4, RoundingMode.HALF_UP);
            BigDecimal totalAmount = cmd.side() == Order.Side.BUY
                    ? grossAmount.add(feeAmount).setScale(4, RoundingMode.HALF_UP)
                    : grossAmount;

            Instant now = Instant.now();

            // Pre-trade rule 1: tradingStatus must be ACTIVE
            if (!snapshot.isTradable()) {
                Order rejected = new Order(
                        UUID.randomUUID(), cmd.userId(), symbol, snapshot.market(), snapshot.currency(),
                        requestedAmount, cmd.side(), cmd.orderType(), accountType,
                        resolvedQuantity, BigDecimal.ZERO, cmd.limitPrice(), estPrice, null,
                        feeAmount, totalAmount, cmd.idempotencyKey(), snapshot.activeSigns(),
                        Order.Status.REJECTED, "STOCK_HALTED", 0L, now, now
                );
                Order savedRejected = orderRepository.save(rejected);
                idempotency.storeOrderId(cmd.userId(), cmd.idempotencyKey(), savedRejected.getId());
                return savedRejected;
            }

            // Pre-trade rule 2: cashBalanceOnly requires CASH_BALANCE account
            if (snapshot.cashBalanceOnly() && accountType != AccountType.CASH_BALANCE) {
                Order rejected = new Order(
                        UUID.randomUUID(), cmd.userId(), symbol, snapshot.market(), snapshot.currency(),
                        requestedAmount, cmd.side(), cmd.orderType(), accountType,
                        resolvedQuantity, BigDecimal.ZERO, cmd.limitPrice(), estPrice, null,
                        feeAmount, totalAmount, cmd.idempotencyKey(), snapshot.activeSigns(),
                        Order.Status.REJECTED, "CASH_BALANCE_REQUIRED", 0L, now, now
                );
                Order savedRejected = orderRepository.save(rejected);
                idempotency.storeOrderId(cmd.userId(), cmd.idempotencyKey(), savedRejected.getId());
                return savedRejected;
            }

            // Valid order -> persist PENDING with applied signs snapshot and enqueue Saga event
            Order order = new Order(
                    UUID.randomUUID(), cmd.userId(), symbol, snapshot.market(), snapshot.currency(),
                    requestedAmount, cmd.side(), cmd.orderType(), accountType,
                    resolvedQuantity, BigDecimal.ZERO, cmd.limitPrice(), estPrice, null,
                    feeAmount, totalAmount, cmd.idempotencyKey(), snapshot.activeSigns(),
                    Order.Status.PENDING, null, 0L, now, now
            );
            Order saved = orderRepository.save(order);
            idempotency.storeOrderId(cmd.userId(), cmd.idempotencyKey(), saved.getId());

            Map<String, String> payload = new LinkedHashMap<>();
            payload.put("eventId", UUID.randomUUID().toString());
            payload.put("orderId", saved.getId().toString());
            payload.put("userId", saved.getUserId().toString());
            payload.put("symbol", saved.getSymbol());
            payload.put("market", saved.getMarket());
            payload.put("currency", saved.getCurrency());
            payload.put("side", saved.getSide().name());
            payload.put("orderType", saved.getOrderType().name());
            payload.put("accountType", saved.getAccountType().name());
            payload.put("quantity", saved.getQuantity().toPlainString());
            payload.put("estimatedPrice", saved.getEstimatedPrice().toPlainString());
            payload.put("feeAmount", saved.getFeeAmount().toPlainString());
            payload.put("totalAmount", saved.getTotalAmount().toPlainString());
            payload.put("occurredAt", now.toString());
            outbox.enqueue("order.created", saved.getId().toString(), payload);
            return saved;
        } catch (RuntimeException ex) {
            idempotency.release(cmd.userId(), cmd.idempotencyKey());
            throw ex;
        }
    }

    @Override
    public List<Order> listMyOrders(UUID userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Override
    public Order getOrder(UUID userId, UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderDomainException("ORDER_NOT_FOUND", "Order not found"));
        if (!order.getUserId().equals(userId)) {
            throw new OrderDomainException("FORBIDDEN", "You do not have permission to access this order");
        }
        return order;
    }

    @Override
    public List<OrderExecution> getOrderExecutions(UUID userId, UUID orderId) {
        getOrder(userId, orderId);
        return executionRepository.findByOrderId(orderId);
    }

    @Override
    @Transactional
    public Order cancelOrder(UUID userId, UUID orderId) {
        Order order = getOrder(userId, orderId);
        if (order.getStatus() != Order.Status.OPEN && order.getStatus() != Order.Status.PENDING) {
            throw new OrderDomainException("CANNOT_CANCEL", "Order in status " + order.getStatus() + " cannot be cancelled");
        }
        order.markCancelled();
        Order saved = orderRepository.save(order);
        outbox.enqueue("order.cancelled", saved.getId().toString(), Map.of(
                "eventId", UUID.randomUUID().toString(),
                "orderId", saved.getId().toString(),
                "userId", saved.getUserId().toString(),
                "symbol", saved.getSymbol(),
                "market", saved.getMarket(),
                "currency", saved.getCurrency(),
                "side", saved.getSide().name(),
                "quantity", saved.getQuantity().toPlainString(),
                "reservedAmount", saved.getTotalAmount().toPlainString(),
                "occurredAt", Instant.now().toString()
        ));
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> findOpenLimitOrderIds() {
        return orderRepository.findOpenLimitOrders().stream()
                .map(Order::getId)
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryMatchLimitOrder(UUID orderId) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || order.getStatus() != Order.Status.OPEN || order.getOrderType() != Order.OrderType.LIMIT) {
            return false;
        }
        if (order.getLimitPrice() == null || order.getLimitPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }

        // Skip halted/suspended stocks
        StockSnapshot snapshot = snapshotCache.getSnapshot(order.getSymbol())
                .orElseGet(() -> marketDataClient.getStockSnapshot(order.getSymbol()));
        if (!snapshot.isTradable()) {
            return false;
        }

        // Pull freshest quote from Redis market:quote:{symbol}, falling back to market:stock:{symbol}
        BigDecimal marketPrice = snapshotCache.getLiveQuotePrice(order.getSymbol())
                .orElse(snapshot.lastPrice());
        if (marketPrice == null || marketPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }

        if (!isLimitPriceCrossed(order, marketPrice)) {
            return false;
        }

        executeMatch(order, marketPrice);
        return true;
    }

    @Override
    @Transactional
    public void handleReservationSucceeded(String eventId, UUID orderId) {
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || order.getStatus() != Order.Status.PENDING) {
            return;
        }
        // Always pull latest server-side price from Redis at execution time
        StockSnapshot snapshot = snapshotCache.getSnapshot(order.getSymbol())
                .orElseGet(() -> marketDataClient.getStockSnapshot(order.getSymbol()));
        BigDecimal marketPrice = snapshotCache.getLiveQuotePrice(order.getSymbol())
                .orElse(snapshot.lastPrice());

        boolean shouldMatch = order.getOrderType() == Order.OrderType.MARKET
                || (snapshot.isTradable() && isLimitPriceCrossed(order, marketPrice));

        if (shouldMatch) {
            BigDecimal execPrice = order.getOrderType() == Order.OrderType.MARKET
                    ? order.getEstimatedPrice()
                    : marketPrice;
            executeMatch(order, execPrice);
        } else {
            order.markOpen();
            orderRepository.save(order);
        }
    }

    private boolean isLimitPriceCrossed(Order order, BigDecimal marketPrice) {
        if (order.getLimitPrice() == null || marketPrice == null) {
            return false;
        }
        if (order.getSide() == Order.Side.BUY) {
            return marketPrice.compareTo(order.getLimitPrice()) <= 0;
        }
        return marketPrice.compareTo(order.getLimitPrice()) >= 0;
    }

    private void executeMatch(Order order, BigDecimal execPrice) {
        BigDecimal execAmount = execPrice.multiply(order.getQuantity()).setScale(4, RoundingMode.HALF_UP);
        BigDecimal feeAmount = execAmount.multiply(feeRate).setScale(4, RoundingMode.HALF_UP);
        BigDecimal vatAmount = feeAmount.multiply(vatRate).setScale(4, RoundingMode.HALF_UP);

        order.markMatched(execPrice);
        Order saved = orderRepository.save(order);

        executionRepository.save(new OrderExecution(
                UUID.randomUUID(),
                saved.getId(),
                saved.getQuantity(),
                execPrice,
                feeAmount,
                vatAmount,
                Instant.now()
        ));

        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("eventId", UUID.randomUUID().toString());
        payload.put("orderId", saved.getId().toString());
        payload.put("userId", saved.getUserId().toString());
        payload.put("symbol", saved.getSymbol());
        payload.put("market", saved.getMarket());
        payload.put("currency", saved.getCurrency());
        payload.put("side", saved.getSide().name());
        payload.put("quantity", saved.getQuantity().toPlainString());
        payload.put("executedPrice", execPrice.toPlainString());
        payload.put("executedAmount", execAmount.toPlainString());
        payload.put("reservedAmount", saved.getTotalAmount().toPlainString());
        payload.put("feeAmount", feeAmount.toPlainString());
        payload.put("vatAmount", vatAmount.toPlainString());
        payload.put("occurredAt", Instant.now().toString());
        outbox.enqueue("order.matched", saved.getId().toString(), payload);
    }

    @Override
    @Transactional
    public void handleReservationFailed(String eventId, UUID orderId, String reason) {
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        orderRepository.findById(orderId).ifPresent(order -> {
            if (order.getStatus() == Order.Status.PENDING) {
                order.markRejected(reason);
                orderRepository.save(order);
            }
        });
    }
}
