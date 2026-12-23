package com.stockapp.order.application.port.out;

import com.stockapp.order.domain.model.Order;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepositoryPort {
    Order save(Order order);
    Optional<Order> findById(UUID id);
    Optional<Order> findByUserIdAndIdempotencyKey(UUID userId, String key);
    List<Order> findByUserIdOrderByCreatedAtDesc(UUID userId);
    List<Order> findOpenLimitOrders();
}
