package com.stockapp.auth.application.port.in;

import java.util.UUID;

public interface TradingPinUseCase {
    void setPin(UUID userId, String currentPassword, String newPin);
    boolean verifyPin(UUID userId, String pin);
    PinStatus getPinStatus(UUID userId);

    record PinStatus(boolean configured, boolean locked, int remainingAttempts) {}
}
