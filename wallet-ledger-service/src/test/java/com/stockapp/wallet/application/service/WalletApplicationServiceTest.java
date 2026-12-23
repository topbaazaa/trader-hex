package com.stockapp.wallet.application.service;

import com.stockapp.wallet.application.port.in.WalletUseCase;
import com.stockapp.wallet.application.port.out.DistributedLockPort;
import com.stockapp.wallet.application.port.out.FxRatePort;
import com.stockapp.wallet.application.port.out.OutboxEventPort;
import com.stockapp.wallet.application.port.out.WalletRepositoryPort;
import com.stockapp.wallet.domain.model.Currency;
import com.stockapp.wallet.domain.model.LedgerEntry;
import com.stockapp.wallet.domain.model.Wallet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class WalletApplicationServiceTest {

    private Map<String, Wallet> wallets;
    private List<LedgerEntry> ledger;
    private List<String> outboxTopics;
    private List<Object> outboxPayloads;
    private BigDecimal fxRate;
    private WalletApplicationService service;

    @BeforeEach
    void setUp() {
        wallets = new HashMap<>();
        ledger = new ArrayList<>();
        outboxTopics = new ArrayList<>();
        outboxPayloads = new ArrayList<>();
        fxRate = new BigDecimal("34.0000");

        WalletRepositoryPort walletRepo = new WalletRepositoryPort() {
            private String key(UUID uid, String cur) { return uid + ":" + cur; }

            @Override
            public Optional<Wallet> findByUserIdAndCurrency(UUID userId, String currency) {
                return Optional.ofNullable(wallets.get(key(userId, currency)));
            }

            @Override
            public Optional<Wallet> findByUserIdAndCurrencyForUpdate(UUID userId, String currency) {
                return Optional.ofNullable(wallets.get(key(userId, currency)));
            }

            @Override
            public Wallet save(Wallet wallet) {
                wallets.put(key(wallet.getUserId(), wallet.getCurrency()), wallet);
                return wallet;
            }

            @Override
            public void appendLedger(LedgerEntry entry) {
                ledger.add(entry);
            }

            @Override
            public List<LedgerEntry> findLedgerByUserId(UUID userId) {
                return ledger.stream().filter(e -> e.userId().equals(userId)).toList();
            }
        };

        DistributedLockPort lockPort = new DistributedLockPort() {
            @Override
            public <T> T executeWithLock(String lockKey, Supplier<T> action) {
                return action.get();
            }
        };

        FxRatePort fxRatePort = () -> fxRate;

        OutboxEventPort outbox = new OutboxEventPort() {
            private final Set<String> seen = new HashSet<>();

            @Override
            public boolean markEventProcessed(String eventId) {
                return seen.add(eventId);
            }

            @Override
            public void enqueue(String topic, String aggregateKey, Object payload) {
                outboxTopics.add(topic);
                outboxPayloads.add(payload);
            }
        };

        service = new WalletApplicationService(walletRepo, lockPort, fxRatePort, outbox);
    }

    @Test
    void exchangesThbToUsdAtomicallyUsingServerSideRateAndAppendsBothLedgerEntries() {
        UUID userId = UUID.randomUUID();
        wallets.put(userId + ":THB", new Wallet(UUID.randomUUID(), userId, new BigDecimal("34000.0000"), BigDecimal.ZERO, "THB", 0L, Instant.now()));
        wallets.put(userId + ":USD", new Wallet(UUID.randomUUID(), userId, new BigDecimal("100.0000"), BigDecimal.ZERO, "USD", 0L, Instant.now()));

        WalletUseCase.ExchangeResult result = service.exchange(userId, Currency.THB, Currency.USD, new BigDecimal("3400.00"));

        assertEquals(new BigDecimal("3400.0000"), result.debitedAmount());
        assertEquals(new BigDecimal("100.0000"), result.creditedAmount());
        assertEquals(new BigDecimal("30600.0000"), result.sourceWallet().getAvailableBalance());
        assertEquals(new BigDecimal("200.0000"), result.targetWallet().getAvailableBalance());
        assertEquals(2, ledger.size());
        assertEquals("FX_CONVERT_OUT", ledger.get(0).entryType());
        assertEquals("FX_CONVERT_IN", ledger.get(1).entryType());
    }

    @Test
    void lockFailsWhenInsufficientFundsAndEmitsReservationFailed() {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        wallets.put(userId + ":THB", new Wallet(UUID.randomUUID(), userId, new BigDecimal("1000.0000"), BigDecimal.ZERO, "THB", 0L, Instant.now()));

        service.handleOrderCreated("evt-lock-fail", orderId, userId, "PTT", "BUY", "THB",
                new BigDecimal("3805.7000"), new BigDecimal("5.7000"));

        Wallet w = wallets.get(userId + ":THB");
        assertEquals(new BigDecimal("1000.0000"), w.getAvailableBalance());
        assertEquals(new BigDecimal("0.0000"), w.getLockedBalance());
        assertEquals(List.of("wallet.funds-reservation-failed"), outboxTopics);
        assertTrue(ledger.isEmpty());
    }

    @Test
    void cancelOrderUnlocksFullReservedFundsWithOrderUnlockLedger() {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        wallets.put(userId + ":THB", new Wallet(UUID.randomUUID(), userId, new BigDecimal("10000.0000"), BigDecimal.ZERO, "THB", 0L, Instant.now()));

        service.handleOrderCreated("evt-lock-1", orderId, userId, "PTT", "BUY", "THB",
                new BigDecimal("3505.2500"), new BigDecimal("5.2500"));
        assertEquals(new BigDecimal("6494.7500"), wallets.get(userId + ":THB").getAvailableBalance());
        assertEquals(new BigDecimal("3505.2500"), wallets.get(userId + ":THB").getLockedBalance());
        assertEquals("ORDER_LOCK", ledger.getFirst().entryType());

        service.handleOrderCancelled("evt-unlock-1", orderId, userId, "PTT", "BUY", "THB",
                new BigDecimal("3505.2500"));
        assertEquals(new BigDecimal("10000.0000"), wallets.get(userId + ":THB").getAvailableBalance());
        assertEquals(new BigDecimal("0.0000"), wallets.get(userId + ":THB").getLockedBalance());
        assertEquals("ORDER_UNLOCK", ledger.get(1).entryType());
    }

    @Test
    void settleLimitBuyBelowLimitPriceRefundsDifferenceAndLogsBuySettleAndRefund() {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        wallets.put(userId + ":USD", new Wallet(UUID.randomUUID(), userId, new BigDecimal("0.0000"), new BigDecimal("1001.5000"), "USD", 0L, Instant.now()));

        // Reserved 1001.50 (Limit 100 * 10 + 1.50 fee), executed at 900.00 + 1.35 fee = 901.35 -> refund 100.15
        service.handleOrderMatched("evt-match-1", orderId, userId, "AAPL", "BUY", "USD",
                new BigDecimal("1001.5000"), new BigDecimal("900.0000"), new BigDecimal("1.3500"));

        Wallet w = wallets.get(userId + ":USD");
        assertEquals(new BigDecimal("0.0000"), w.getLockedBalance());
        assertEquals(new BigDecimal("100.1500"), w.getAvailableBalance());
        assertTrue(ledger.stream().anyMatch(e -> "BUY_SETTLE".equals(e.entryType())));
        assertTrue(ledger.stream().anyMatch(e -> "FEE".equals(e.entryType())));
        LedgerEntry refund = ledger.stream().filter(e -> "ORDER_REFUND".equals(e.entryType())).findFirst().orElseThrow();
        assertEquals(new BigDecimal("100.1500"), refund.amount());
    }
}
