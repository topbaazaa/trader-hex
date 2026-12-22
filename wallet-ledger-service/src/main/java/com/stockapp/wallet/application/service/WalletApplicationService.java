package com.stockapp.wallet.application.service;

import com.stockapp.wallet.application.port.in.WalletUseCase;
import com.stockapp.wallet.application.port.out.DistributedLockPort;
import com.stockapp.wallet.application.port.out.OutboxEventPort;
import com.stockapp.wallet.application.port.out.WalletRepositoryPort;
import com.stockapp.wallet.domain.exception.WalletDomainException;
import com.stockapp.wallet.domain.model.LedgerEntry;
import com.stockapp.wallet.domain.model.Wallet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class WalletApplicationService implements WalletUseCase {

    private final WalletRepositoryPort walletRepository;
    private final DistributedLockPort distributedLock;
    private final OutboxEventPort outbox;

    public WalletApplicationService(WalletRepositoryPort walletRepository,
                                    DistributedLockPort distributedLock,
                                    OutboxEventPort outbox) {
        this.walletRepository = walletRepository;
        this.distributedLock = distributedLock;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public Wallet getWallet(UUID userId) {
        return walletRepository.findByUserId(userId).orElseGet(() -> createEmptyWallet(userId));
    }

    @Override
    @Transactional
    public Wallet deposit(UUID userId, BigDecimal amount, String description) {
        return distributedLock.executeWithLock("wallet:" + userId, () -> {
            Wallet wallet = lockOrCreateWallet(userId);
            BigDecimal before = wallet.getAvailableBalance();
            wallet.deposit(amount);
            Wallet saved = walletRepository.save(wallet);
            walletRepository.appendLedger(new LedgerEntry(
                    UUID.randomUUID(), userId, "DEPOSIT", "CREDIT",
                    scale(amount), before, saved.getAvailableBalance(),
                    UUID.randomUUID().toString(),
                    description == null || description.isBlank() ? "Cash deposit" : description,
                    Instant.now()
            ));
            return saved;
        });
    }

    @Override
    @Transactional
    public Wallet withdraw(UUID userId, BigDecimal amount, String description) {
        return distributedLock.executeWithLock("wallet:" + userId, () -> {
            Wallet wallet = lockOrCreateWallet(userId);
            BigDecimal before = wallet.getAvailableBalance();
            wallet.withdraw(amount);
            Wallet saved = walletRepository.save(wallet);
            walletRepository.appendLedger(new LedgerEntry(
                    UUID.randomUUID(), userId, "WITHDRAW", "DEBIT",
                    scale(amount), before, saved.getAvailableBalance(),
                    UUID.randomUUID().toString(),
                    description == null || description.isBlank() ? "Cash withdrawal" : description,
                    Instant.now()
            ));
            return saved;
        });
    }

    @Override
    public List<LedgerEntry> getLedger(UUID userId) {
        return walletRepository.findLedgerByUserId(userId);
    }

    @Override
    @Transactional
    public void handleOrderCreated(String eventId, UUID orderId, UUID userId, String symbol,
                                   String side, BigDecimal totalAmount, BigDecimal feeAmount) {
        if (!"BUY".equalsIgnoreCase(side)) {
            return;
        }
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        distributedLock.executeWithLock("wallet:" + userId, () -> {
            Wallet wallet = lockOrCreateWallet(userId);
            BigDecimal before = wallet.getAvailableBalance();
            try {
                wallet.lock(totalAmount);
                Wallet saved = walletRepository.save(wallet);
                walletRepository.appendLedger(new LedgerEntry(
                        UUID.randomUUID(), userId, "LOCK_BUY", "DEBIT",
                        scale(totalAmount), before, saved.getAvailableBalance(),
                        orderId.toString(),
                        "Reserved funds for BUY " + symbol,
                        Instant.now()
                ));
                outbox.enqueue("wallet.funds-reserved", orderId.toString(), Map.of(
                        "eventId", UUID.randomUUID().toString(),
                        "orderId", orderId.toString(),
                        "userId", userId.toString(),
                        "symbol", symbol,
                        "reservedAmount", scale(totalAmount).toPlainString(),
                        "occurredAt", Instant.now().toString()
                ));
            } catch (WalletDomainException ex) {
                outbox.enqueue("wallet.funds-reservation-failed", orderId.toString(), Map.of(
                        "eventId", UUID.randomUUID().toString(),
                        "orderId", orderId.toString(),
                        "userId", userId.toString(),
                        "symbol", symbol,
                        "reason", ex.getMessage(),
                        "occurredAt", Instant.now().toString()
                ));
            }
            return null;
        });
    }

    @Override
    @Transactional
    public void handleOrderMatched(String eventId, UUID orderId, UUID userId, String symbol,
                                   String side, BigDecimal reservedAmount, BigDecimal executedAmount,
                                   BigDecimal feeAmount) {
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        distributedLock.executeWithLock("wallet:" + userId, () -> {
            Wallet wallet = lockOrCreateWallet(userId);
            if ("BUY".equalsIgnoreCase(side)) {
                BigDecimal totalDebit = scale(executedAmount.add(feeAmount));
                BigDecimal lockBefore = wallet.getLockedBalance();
                wallet.settleLockedDebit(reservedAmount);
                // Refund any difference if matched price was better than reserved limit price
                BigDecimal refund = scale(reservedAmount.subtract(totalDebit));
                if (refund.compareTo(BigDecimal.ZERO) > 0) {
                    wallet.deposit(refund);
                }
                Wallet saved = walletRepository.save(wallet);
                walletRepository.appendLedger(new LedgerEntry(
                        UUID.randomUUID(), userId, "TRADE_BUY", "DEBIT",
                        scale(executedAmount), lockBefore, saved.getLockedBalance(),
                        orderId.toString(),
                        "Executed BUY " + symbol,
                        Instant.now()
                ));
                if (feeAmount.compareTo(BigDecimal.ZERO) > 0) {
                    walletRepository.appendLedger(new LedgerEntry(
                            UUID.randomUUID(), userId, "FEE", "DEBIT",
                            scale(feeAmount), saved.getAvailableBalance(), saved.getAvailableBalance(),
                            orderId.toString(),
                            "Commission fee BUY " + symbol,
                            Instant.now()
                    ));
                }
            } else {
                BigDecimal netProceeds = scale(executedAmount.subtract(feeAmount));
                BigDecimal before = wallet.getAvailableBalance();
                wallet.deposit(netProceeds);
                Wallet saved = walletRepository.save(wallet);
                walletRepository.appendLedger(new LedgerEntry(
                        UUID.randomUUID(), userId, "TRADE_SELL", "CREDIT",
                        netProceeds, before, saved.getAvailableBalance(),
                        orderId.toString(),
                        "Proceeds SELL " + symbol + " (net of fee " + scale(feeAmount).toPlainString() + ")",
                        Instant.now()
                ));
            }
            return null;
        });
    }

    @Override
    @Transactional
    public void handleOrderCancelled(String eventId, UUID orderId, UUID userId, String symbol,
                                     String side, BigDecimal reservedAmount) {
        if (!"BUY".equalsIgnoreCase(side)) {
            return;
        }
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        distributedLock.executeWithLock("wallet:" + userId, () -> {
            Wallet wallet = lockOrCreateWallet(userId);
            BigDecimal before = wallet.getAvailableBalance();
            wallet.unlock(reservedAmount);
            Wallet saved = walletRepository.save(wallet);
            walletRepository.appendLedger(new LedgerEntry(
                    UUID.randomUUID(), userId, "UNLOCK_BUY", "CREDIT",
                    scale(reservedAmount), before, saved.getAvailableBalance(),
                    orderId.toString(),
                    "Released funds for cancelled BUY " + symbol,
                    Instant.now()
            ));
            return null;
        });
    }

    private Wallet lockOrCreateWallet(UUID userId) {
        return walletRepository.findByUserIdForUpdate(userId)
                .orElseGet(() -> createEmptyWallet(userId));
    }

    private Wallet createEmptyWallet(UUID userId) {
        return walletRepository.save(new Wallet(
                userId, BigDecimal.ZERO, BigDecimal.ZERO, "USD", 0L, Instant.now()
        ));
    }

    private BigDecimal scale(BigDecimal val) {
        return val.setScale(4, RoundingMode.HALF_UP);
    }
}
