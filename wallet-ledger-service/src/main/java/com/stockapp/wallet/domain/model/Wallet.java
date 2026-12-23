package com.stockapp.wallet.domain.model;

import com.stockapp.wallet.domain.exception.WalletDomainException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

public class Wallet {
    private final UUID id;
    private final UUID userId;
    private final String currency;
    private BigDecimal availableBalance;
    private BigDecimal lockedBalance;
    private long version;
    private Instant updatedAt;

    public Wallet(UUID id, UUID userId, BigDecimal availableBalance, BigDecimal lockedBalance,
                  String currency, long version, Instant updatedAt) {
        this.id = id;
        this.userId = userId;
        this.availableBalance = scale(availableBalance);
        this.lockedBalance = scale(lockedBalance);
        this.currency = currency;
        this.version = version;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public BigDecimal getAvailableBalance() { return availableBalance; }
    public BigDecimal getLockedBalance() { return lockedBalance; }
    public String getCurrency() { return currency; }
    public long getVersion() { return version; }
    public Instant getUpdatedAt() { return updatedAt; }

    public BigDecimal getTotalBalance() {
        return scale(availableBalance.add(lockedBalance));
    }

    public void deposit(BigDecimal amount) {
        BigDecimal amt = requirePositive(amount);
        this.availableBalance = scale(this.availableBalance.add(amt));
        this.updatedAt = Instant.now();
    }

    public void withdraw(BigDecimal amount) {
        BigDecimal amt = requirePositive(amount);
        if (this.availableBalance.compareTo(amt) < 0) {
            throw new WalletDomainException("INSUFFICIENT_FUNDS", "Insufficient " + currency + " available balance");
        }
        this.availableBalance = scale(this.availableBalance.subtract(amt));
        this.updatedAt = Instant.now();
    }

    public void lock(BigDecimal amount) {
        BigDecimal amt = requirePositive(amount);
        if (this.availableBalance.compareTo(amt) < 0) {
            throw new WalletDomainException("INSUFFICIENT_FUNDS", "Insufficient " + currency + " available balance to place order");
        }
        this.availableBalance = scale(this.availableBalance.subtract(amt));
        this.lockedBalance = scale(this.lockedBalance.add(amt));
        this.updatedAt = Instant.now();
    }

    public void unlock(BigDecimal amount) {
        BigDecimal amt = requirePositive(amount);
        BigDecimal toRelease = amt.min(this.lockedBalance);
        this.lockedBalance = scale(this.lockedBalance.subtract(toRelease));
        this.availableBalance = scale(this.availableBalance.add(toRelease));
        this.updatedAt = Instant.now();
    }

    public void settleLockedDebit(BigDecimal amount) {
        BigDecimal amt = requirePositive(amount);
        if (this.lockedBalance.compareTo(amt) < 0) {
            throw new WalletDomainException("INSUFFICIENT_LOCKED_FUNDS", "Locked " + currency + " balance lower than settlement amount");
        }
        this.lockedBalance = scale(this.lockedBalance.subtract(amt));
        this.updatedAt = Instant.now();
    }

    private static BigDecimal requirePositive(BigDecimal val) {
        if (val == null || val.compareTo(BigDecimal.ZERO) <= 0) {
            throw new WalletDomainException("INVALID_AMOUNT", "Amount must be greater than zero");
        }
        return scale(val);
    }

    private static BigDecimal scale(BigDecimal val) {
        return val.setScale(4, RoundingMode.HALF_UP);
    }
}
