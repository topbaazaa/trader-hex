package com.stockapp.order.application.port.out;

import java.util.Optional;
import java.util.UUID;

public interface IdempotencyPort {
    boolean tryReserve(UUID userId, String idempotencyKey);
    void release(UUID userId, String idempotencyKey);
    Optional<UUID> getOrderId(UUID userId, String idempotencyKey);
    void storeOrderId(UUID userId, String idempotencyKey, UUID orderId);
}
