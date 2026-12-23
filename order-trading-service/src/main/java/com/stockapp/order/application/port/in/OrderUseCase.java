package com.stockapp.order.application.port.in;

import com.stockapp.order.domain.model.AccountType;
import com.stockapp.order.domain.model.Order;
import com.stockapp.order.domain.model.OrderExecution;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface OrderUseCase {
    Order placeOrder(PlaceOrderCommand cmd);
    List<Order> listMyOrders(UUID userId);
    Order getOrder(UUID userId, UUID orderId);
    List<OrderExecution> getOrderExecutions(UUID userId, UUID orderId);
    Order cancelOrder(UUID userId, UUID orderId);
    List<UUID> findOpenLimitOrderIds();
    boolean tryMatchLimitOrder(UUID orderId);
    void handleReservationSucceeded(String eventId, UUID orderId);
    void handleReservationFailed(String eventId, UUID orderId, String reason);

    record PlaceOrderCommand(
            UUID userId,
            String bearerToken,
            String idempotencyKey,
            String symbol,
            Order.Side side,
            Order.OrderType orderType,
            AccountType accountType,
            BigDecimal quantity,
            BigDecimal amountUsd,
            BigDecimal limitPrice,
            String tradingPin
    ) {}
}
