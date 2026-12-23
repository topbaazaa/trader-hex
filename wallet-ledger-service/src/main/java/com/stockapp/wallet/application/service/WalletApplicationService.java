package com.stockapp.wallet.application.service;

import com.stockapp.wallet.application.port.in.WalletUseCase;
import com.stockapp.wallet.application.port.out.DistributedLockPort;
import com.stockapp.wallet.application.port.out.FxRatePort;
import com.stockapp.wallet.application.port.out.OutboxEventPort;
import com.stockapp.wallet.application.port.out.WalletRepositoryPort;
import com.stockapp.wallet.domain.exception.WalletDomainException;
import com.stockapp.wallet.domain.model.Currency;
import com.stockapp.wallet.domain.model.LedgerEntry;
import com.stockapp.wallet.domain.model.Wallet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Service
public class WalletApplicationService implements WalletUseCase {

    private final WalletRepositoryPort walletRepository;
    private final DistributedLockPort distributedLock;
    private final FxRatePort fxRatePort;
    private final OutboxEventPort outbox;

    public WalletApplicationService(WalletRepositoryPort walletRepository,
                                    DistributedLockPort distributedLock,
                                    FxRatePort fxRatePort,
                                    OutboxEventPort outbox) {
        this.walletRepository = walletRepository;
        this.distributedLock = distributedLock;
        this.fxRatePort = fxRatePort;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public List<Wallet> getWallets(UUID userId) {
        Wallet thb = getOrCreateWallet(userId, Currency.THB);
        Wallet usd = getOrCreateWallet(userId, Currency.USD);
        return List.of(thb, usd);
    }

    @Override
    @Transactional
    public Wallet getWallet(UUID userId, Currency currency) {
        return getOrCreateWallet(userId, currency == null ? Currency.USD : currency);
    }

    @Override
    @Transactional
    public Wallet deposit(UUID userId, Currency currency, BigDecimal amount, String description) {
        Currency cur = currency == null ? Currency.THB : currency;
        return distributedLock.executeWithLock("wallet:" + userId, () -> {
            Wallet wallet = lockOrCreateWallet(userId, cur);
            BigDecimal before = wallet.getAvailableBalance();
            wallet.deposit(amount);
            Wallet saved = walletRepository.save(wallet);
            walletRepository.appendLedger(new LedgerEntry(
                    UUID.randomUUID(), userId, "DEPOSIT", cur.name(), "CREDIT",
                    scale(amount), before, saved.getAvailableBalance(), null,
                    UUID.randomUUID().toString(),
                    description == null || description.isBlank() ? cur.name() + " cash deposit" : description,
                    Instant.now()
            ));
            return saved;
        });
    }

    @Override
    @Transactional
    public Wallet withdraw(UUID userId, Currency currency, BigDecimal amount, String description) {
        Currency cur = currency == null ? Currency.THB : currency;
        return distributedLock.executeWithLock("wallet:" + userId, () -> {
            Wallet wallet = lockOrCreateWallet(userId, cur);
            BigDecimal before = wallet.getAvailableBalance();
            wallet.withdraw(amount);
            Wallet saved = walletRepository.save(wallet);
            walletRepository.appendLedger(new LedgerEntry(
                    UUID.randomUUID(), userId, "WITHDRAW", cur.name(), "DEBIT",
                    scale(amount), before, saved.getAvailableBalance(), null,
                    UUID.randomUUID().toString(),
                    description == null || description.isBlank() ? cur.name() + " cash withdrawal" : description,
                    Instant.now()
            ));
            return saved;
        });
    }

    @Override
    @Transactional
    public ExchangeResult exchange(UUID userId, Currency fromCurrency, Currency toCurrency, BigDecimal amount) {
        if (fromCurrency == null || toCurrency == null || fromCurrency == toCurrency) {
            throw new WalletDomainException("INVALID_FX_PAIR", "Source and target currencies must differ (THB <-> USD)");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new WalletDomainException("INVALID_AMOUNT", "Exchange amount must be greater than zero");
        }

        // Always fetch authoritative live USD/THB rate server-side from Redis (market:fx:USDTHB)
        BigDecimal usdThbRate = fxRatePort.getUsdThbRate();
        if (usdThbRate == null || usdThbRate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new WalletDomainException("FX_RATE_UNAVAILABLE", "Live USD/THB rate is currently unavailable");
        }

        BigDecimal debitAmount = scale(amount);
        BigDecimal creditAmount = (fromCurrency == Currency.THB)
                ? debitAmount.divide(usdThbRate, 4, RoundingMode.DOWN)
                : debitAmount.multiply(usdThbRate).setScale(4, RoundingMode.HALF_UP);

        if (creditAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new WalletDomainException("AMOUNT_TOO_SMALL", "Converted amount is too small");
        }

        String refId = UUID.randomUUID().toString();
        return distributedLock.executeWithLock("wallet:" + userId, () -> {
            // Lock wallets in deterministic currency order (THB before USD) to prevent deadlocks
            Wallet thbWallet = lockOrCreateWallet(userId, Currency.THB);
            Wallet usdWallet = lockOrCreateWallet(userId, Currency.USD);

            Wallet source = fromCurrency == Currency.THB ? thbWallet : usdWallet;
            Wallet target = toCurrency == Currency.THB ? thbWallet : usdWallet;

            BigDecimal sourceBefore = source.getAvailableBalance();
            BigDecimal targetBefore = target.getAvailableBalance();

            source.withdraw(debitAmount);
            target.deposit(creditAmount);

            Wallet savedSource = walletRepository.save(source);
            Wallet savedTarget = walletRepository.save(target);
            Instant now = Instant.now();

            walletRepository.appendLedger(new LedgerEntry(
                    UUID.randomUUID(), userId, "FX_CONVERT_OUT", fromCurrency.name(), "DEBIT",
                    debitAmount, sourceBefore, savedSource.getAvailableBalance(), scale(usdThbRate),
                    refId, "FX convert " + fromCurrency + " -> " + toCurrency + " @ " + scale(usdThbRate).toPlainString(), now
            ));
            walletRepository.appendLedger(new LedgerEntry(
                    UUID.randomUUID(), userId, "FX_CONVERT_IN", toCurrency.name(), "CREDIT",
                    creditAmount, targetBefore, savedTarget.getAvailableBalance(), scale(usdThbRate),
                    refId, "FX convert " + fromCurrency + " -> " + toCurrency + " @ " + scale(usdThbRate).toPlainString(), now
            ));

            return new ExchangeResult(
                    fromCurrency.name(), toCurrency.name(), debitAmount, creditAmount,
                    scale(usdThbRate), savedSource, savedTarget
            );
        });
    }

    @Override
    public List<LedgerEntry> getLedger(UUID userId) {
        return walletRepository.findLedgerByUserId(userId);
    }

    @Override
    @Transactional
    public void handleOrderCreated(String eventId, UUID orderId, UUID userId, String symbol,
                                   String side, String currency, BigDecimal totalAmount, BigDecimal feeAmount) {
        if (!"BUY".equalsIgnoreCase(side)) {
            return;
        }
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        Currency cur = parseCurrency(currency);
        distributedLock.executeWithLock("wallet:" + userId, () -> {
            Wallet wallet = lockOrCreateWallet(userId, cur);
            BigDecimal before = wallet.getAvailableBalance();
            try {
                wallet.lock(totalAmount);
                Wallet saved = walletRepository.save(wallet);
                walletRepository.appendLedger(new LedgerEntry(
                        UUID.randomUUID(), userId, "ORDER_LOCK", cur.name(), "DEBIT",
                        scale(totalAmount), before, saved.getAvailableBalance(), null,
                        orderId.toString(),
                        "Reserved " + cur.name() + " funds for BUY " + symbol,
                        Instant.now()
                ));
                outbox.enqueue("wallet.funds-reserved", orderId.toString(), Map.of(
                        "eventId", UUID.randomUUID().toString(),
                        "orderId", orderId.toString(),
                        "userId", userId.toString(),
                        "symbol", symbol,
                        "currency", cur.name(),
                        "reservedAmount", scale(totalAmount).toPlainString(),
                        "occurredAt", Instant.now().toString()
                ));
            } catch (WalletDomainException ex) {
                outbox.enqueue("wallet.funds-reservation-failed", orderId.toString(), Map.of(
                        "eventId", UUID.randomUUID().toString(),
                        "orderId", orderId.toString(),
                        "userId", userId.toString(),
                        "symbol", symbol,
                        "currency", cur.name(),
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
                                   String side, String currency, BigDecimal reservedAmount,
                                   BigDecimal executedAmount, BigDecimal feeAmount) {
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        Currency cur = parseCurrency(currency);
        distributedLock.executeWithLock("wallet:" + userId, () -> {
            Wallet wallet = lockOrCreateWallet(userId, cur);
            if ("BUY".equalsIgnoreCase(side)) {
                BigDecimal totalDebit = scale(executedAmount.add(feeAmount));
                BigDecimal lockBefore = wallet.getLockedBalance();
                BigDecimal availBefore = wallet.getAvailableBalance();
                wallet.settleLockedDebit(reservedAmount);
                BigDecimal refund = scale(reservedAmount.subtract(totalDebit));
                if (refund.compareTo(BigDecimal.ZERO) > 0) {
                    wallet.deposit(refund);
                }
                Wallet saved = walletRepository.save(wallet);
                Instant now = Instant.now();
                walletRepository.appendLedger(new LedgerEntry(
                        UUID.randomUUID(), userId, "BUY_SETTLE", cur.name(), "DEBIT",
                        scale(executedAmount), lockBefore, saved.getLockedBalance(), null,
                        orderId.toString(),
                        "Settled BUY " + symbol + " from locked funds",
                        now
                ));
                if (feeAmount.compareTo(BigDecimal.ZERO) > 0) {
                    walletRepository.appendLedger(new LedgerEntry(
                            UUID.randomUUID(), userId, "FEE", cur.name(), "DEBIT",
                            scale(feeAmount), saved.getAvailableBalance(), saved.getAvailableBalance(), null,
                            orderId.toString(),
                            "Commission fee BUY " + symbol,
                            now
                    ));
                }
                if (refund.compareTo(BigDecimal.ZERO) > 0) {
                    walletRepository.appendLedger(new LedgerEntry(
                            UUID.randomUUID(), userId, "ORDER_REFUND", cur.name(), "CREDIT",
                            refund, availBefore, saved.getAvailableBalance(), null,
                            orderId.toString(),
                            "Price improvement refund for BUY " + symbol,
                            now
                    ));
                }
            } else {
                BigDecimal netProceeds = scale(executedAmount.subtract(feeAmount));
                BigDecimal before = wallet.getAvailableBalance();
                wallet.deposit(netProceeds);
                Wallet saved = walletRepository.save(wallet);
                walletRepository.appendLedger(new LedgerEntry(
                        UUID.randomUUID(), userId, "TRADE_SELL", cur.name(), "CREDIT",
                        netProceeds, before, saved.getAvailableBalance(), null,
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
                                     String side, String currency, BigDecimal reservedAmount) {
        if (!"BUY".equalsIgnoreCase(side)) {
            return;
        }
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        Currency cur = parseCurrency(currency);
        distributedLock.executeWithLock("wallet:" + userId, () -> {
            Wallet wallet = lockOrCreateWallet(userId, cur);
            BigDecimal before = wallet.getAvailableBalance();
            wallet.unlock(reservedAmount);
            Wallet saved = walletRepository.save(wallet);
            walletRepository.appendLedger(new LedgerEntry(
                    UUID.randomUUID(), userId, "ORDER_UNLOCK", cur.name(), "CREDIT",
                    scale(reservedAmount), before, saved.getAvailableBalance(), null,
                    orderId.toString(),
                    "Released " + cur.name() + " funds for cancelled BUY " + symbol,
                    Instant.now()
            ));
            return null;
        });
    }

    private Wallet getOrCreateWallet(UUID userId, Currency currency) {
        return walletRepository.findByUserIdAndCurrency(userId, currency.name())
                .orElseGet(() -> createEmptyWallet(userId, currency));
    }

    private Wallet lockOrCreateWallet(UUID userId, Currency currency) {
        return walletRepository.findByUserIdAndCurrencyForUpdate(userId, currency.name())
                .orElseGet(() -> createEmptyWallet(userId, currency));
    }

    private Wallet createEmptyWallet(UUID userId, Currency currency) {
        return walletRepository.save(new Wallet(
                UUID.randomUUID(), userId, BigDecimal.ZERO, BigDecimal.ZERO, currency.name(), 0L, Instant.now()
        ));
    }

    private Currency parseCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            return Currency.USD;
        }
        return Currency.valueOf(currency.trim().toUpperCase(Locale.ROOT));
    }

    private BigDecimal scale(BigDecimal val) {
        return val.setScale(4, RoundingMode.HALF_UP);
    }
}
