package com.stockapp.order.adapter.out.cache;

import com.stockapp.order.application.port.out.IdempotencyPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Component
public class RedisIdempotencyAdapter implements IdempotencyPort {

    private static final String PREFIX = "idempotency:order:";
    private static final String PENDING_VALUE = "PENDING";
    private static final Duration TTL = Duration.ofHours(24);

    private final StringRedisTemplate redisTemplate;

    public RedisIdempotencyAdapter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean tryReserve(UUID userId, String idempotencyKey) {
        Boolean ok = redisTemplate.opsForValue().setIfAbsent(key(userId, idempotencyKey), PENDING_VALUE, TTL);
        return Boolean.TRUE.equals(ok);
    }

    @Override
    public void release(UUID userId, String idempotencyKey) {
        redisTemplate.delete(key(userId, idempotencyKey));
    }

    @Override
    public Optional<UUID> getOrderId(UUID userId, String idempotencyKey) {
        String value = redisTemplate.opsForValue().get(key(userId, idempotencyKey));
        if (value == null || PENDING_VALUE.equals(value)) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    @Override
    public void storeOrderId(UUID userId, String idempotencyKey, UUID orderId) {
        redisTemplate.opsForValue().set(key(userId, idempotencyKey), orderId.toString(), TTL);
    }

    private String key(UUID userId, String idempotencyKey) {
        return PREFIX + userId + ":" + idempotencyKey;
    }
}
