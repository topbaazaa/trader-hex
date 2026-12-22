package com.stockapp.auth.adapter.out.cache;

import com.stockapp.auth.application.port.out.PinAttemptPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

@Component
public class RedisPinAttemptAdapter implements PinAttemptPort {

    private static final int MAX_ATTEMPTS = 3;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    private static final String ATTEMPTS_PREFIX = "pin:attempts:";
    private static final String LOCK_PREFIX = "pin:locked:";

    private final StringRedisTemplate redisTemplate;

    public RedisPinAttemptAdapter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean isLocked(UUID userId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(LOCK_PREFIX + userId));
    }

    @Override
    public int recordFailureAndLockIfExceeded(UUID userId) {
        String key = ATTEMPTS_PREFIX + userId;
        Long count = redisTemplate.opsForValue().increment(key);
        redisTemplate.expire(key, LOCK_DURATION);
        int failures = count == null ? 1 : count.intValue();
        if (failures >= MAX_ATTEMPTS) {
            redisTemplate.opsForValue().set(LOCK_PREFIX + userId, "1", LOCK_DURATION);
        }
        return failures;
    }

    @Override
    public int getFailedAttempts(UUID userId) {
        String val = redisTemplate.opsForValue().get(ATTEMPTS_PREFIX + userId);
        return val == null ? 0 : Integer.parseInt(val);
    }

    @Override
    public void clearAttempts(UUID userId) {
        redisTemplate.delete(ATTEMPTS_PREFIX + userId);
        redisTemplate.delete(LOCK_PREFIX + userId);
    }

    @Override
    public int getMaxAttempts() {
        return MAX_ATTEMPTS;
    }
}
