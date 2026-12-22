package com.stockapp.wallet.adapter.out.cache;

import com.stockapp.wallet.application.port.out.DistributedLockPort;
import com.stockapp.wallet.domain.exception.WalletDomainException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

@Component
public class RedisDistributedLockAdapter implements DistributedLockPort {

    private static final String LOCK_PREFIX = "lock:";
    private static final Duration LOCK_TTL = Duration.ofSeconds(10);
    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class
    );

    private final StringRedisTemplate redisTemplate;

    public RedisDistributedLockAdapter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public <T> T executeWithLock(String key, Supplier<T> action) {
        String lockKey = LOCK_PREFIX + key;
        String token = UUID.randomUUID().toString();
        boolean acquired = false;
        for (int attempt = 0; attempt < 10; attempt++) {
            Boolean ok = redisTemplate.opsForValue().setIfAbsent(lockKey, token, LOCK_TTL);
            if (Boolean.TRUE.equals(ok)) {
                acquired = true;
                break;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        if (!acquired) {
            throw new WalletDomainException("LOCK_TIMEOUT", "Wallet is busy, please retry");
        }
        try {
            return action.get();
        } finally {
            redisTemplate.execute(RELEASE_SCRIPT, List.of(lockKey), token);
        }
    }
}
