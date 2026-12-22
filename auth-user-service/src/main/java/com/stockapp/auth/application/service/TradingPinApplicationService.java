package com.stockapp.auth.application.service;

import com.stockapp.auth.application.port.in.TradingPinUseCase;
import com.stockapp.auth.application.port.out.PasswordHasherPort;
import com.stockapp.auth.application.port.out.PinAttemptPort;
import com.stockapp.auth.application.port.out.UserRepositoryPort;
import com.stockapp.auth.domain.exception.AuthDomainException;
import com.stockapp.auth.domain.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class TradingPinApplicationService implements TradingPinUseCase {

    private final UserRepositoryPort userRepository;
    private final PasswordHasherPort passwordHasher;
    private final PinAttemptPort pinAttempts;

    public TradingPinApplicationService(UserRepositoryPort userRepository,
                                        PasswordHasherPort passwordHasher,
                                        PinAttemptPort pinAttempts) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.pinAttempts = pinAttempts;
    }

    @Override
    @Transactional
    public void setPin(UUID userId, String currentPassword, String newPin) {
        if (newPin == null || !newPin.matches("\\d{6}")) {
            throw new AuthDomainException("INVALID_PIN_FORMAT", "Trading PIN must be exactly 6 digits");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthDomainException("USER_NOT_FOUND", "User not found"));
        if (!passwordHasher.matches(currentPassword, user.getPasswordHash())) {
            throw new AuthDomainException("INVALID_CREDENTIALS", "Current password is incorrect");
        }
        user.updateTradingPinHash(passwordHasher.hash(newPin));
        userRepository.save(user);
        pinAttempts.clearAttempts(userId);
    }

    @Override
    public boolean verifyPin(UUID userId, String pin) {
        if (pinAttempts.isLocked(userId)) {
            throw new AuthDomainException("PIN_LOCKED", "Trading PIN is temporarily locked due to too many failed attempts. Try again in 15 minutes.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthDomainException("USER_NOT_FOUND", "User not found"));
        if (!user.hasTradingPin()) {
            throw new AuthDomainException("PIN_NOT_SET", "Please set your 6-digit Trading PIN before trading");
        }
        if (pin == null || !passwordHasher.matches(pin, user.getTradingPinHash())) {
            int failures = pinAttempts.recordFailureAndLockIfExceeded(userId);
            int remaining = Math.max(0, pinAttempts.getMaxAttempts() - failures);
            if (remaining == 0) {
                throw new AuthDomainException("PIN_LOCKED", "Trading PIN locked for 15 minutes after 3 failed attempts");
            }
            throw new AuthDomainException("INVALID_PIN", "Incorrect Trading PIN. Remaining attempts: " + remaining);
        }
        pinAttempts.clearAttempts(userId);
        return true;
    }

    @Override
    public PinStatus getPinStatus(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthDomainException("USER_NOT_FOUND", "User not found"));
        boolean locked = pinAttempts.isLocked(userId);
        int failed = pinAttempts.getFailedAttempts(userId);
        int remaining = locked ? 0 : Math.max(0, pinAttempts.getMaxAttempts() - failed);
        return new PinStatus(user.hasTradingPin(), locked, remaining);
    }
}
