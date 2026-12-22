package com.stockapp.auth.application.port.out;

import java.util.UUID;

public interface PinAttemptPort {
    boolean isLocked(UUID userId);
    int recordFailureAndLockIfExceeded(UUID userId);
    int getFailedAttempts(UUID userId);
    void clearAttempts(UUID userId);
    int getMaxAttempts();
}
