package com.stockapp.wallet.application.port.out;

import java.util.function.Supplier;

public interface DistributedLockPort {
    <T> T executeWithLock(String key, Supplier<T> action);
}
