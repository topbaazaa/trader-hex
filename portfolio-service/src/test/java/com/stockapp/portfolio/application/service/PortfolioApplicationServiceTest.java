package com.stockapp.portfolio.application.service;

import com.stockapp.portfolio.application.port.in.PortfolioUseCase;
import com.stockapp.portfolio.application.port.out.HoldingRepositoryPort;
import com.stockapp.portfolio.application.port.out.MarketPriceClientPort;
import com.stockapp.portfolio.application.port.out.OutboxEventPort;
import com.stockapp.portfolio.application.port.out.PortfolioHistoryRepositoryPort;
import com.stockapp.portfolio.application.port.out.WalletClientPort;
import com.stockapp.portfolio.domain.model.Holding;
import com.stockapp.portfolio.domain.model.PortfolioHistoryItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioApplicationServiceTest {

    private final UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private List<Holding> storedHoldings;
    private Map<String, MarketPriceClientPort.StockQuote> quotes;
    private BigDecimal usdThbRate;
    private WalletClientPort.WalletBalances walletBalances;
    private List<PortfolioHistoryItem> savedHistory;
    private List<String> outboxTopics;
    private PortfolioApplicationService service;

    @BeforeEach
    void setUp() {
        storedHoldings = new ArrayList<>();
        quotes = new HashMap<>();
        usdThbRate = new BigDecimal("35.0000");
        walletBalances = new WalletClientPort.WalletBalances(
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        savedHistory = new ArrayList<>();
        outboxTopics = new ArrayList<>();

        HoldingRepositoryPort holdingRepo = new HoldingRepositoryPort() {
            @Override
            public List<Holding> findByUserId(UUID uid) {
                return storedHoldings.stream().filter(h -> h.getUserId().equals(uid)).toList();
            }

            @Override
            public Optional<Holding> findByUserIdAndSymbolForUpdate(UUID uid, String symbol) {
                return storedHoldings.stream()
                        .filter(h -> h.getUserId().equals(uid) && h.getSymbol().equals(symbol))
                        .findFirst();
            }

            @Override
            public Holding save(Holding holding) {
                storedHoldings.removeIf(h -> h.getUserId().equals(holding.getUserId())
                        && h.getSymbol().equals(holding.getSymbol()));
                storedHoldings.add(holding);
                return holding;
            }
        };

        MarketPriceClientPort marketClient = new MarketPriceClientPort() {
            @Override
            public Optional<StockQuote> getQuote(String symbol) {
                return Optional.ofNullable(quotes.get(symbol));
            }

            @Override
            public BigDecimal getUsdThbRate() {
                return usdThbRate;
            }
        };

        OutboxEventPort outbox = new OutboxEventPort() {
            private final Set<String> processed = new HashSet<>();

            @Override
            public boolean markEventProcessed(String eventId) {
                return processed.add(eventId);
            }

            @Override
            public void enqueue(String topic, String aggregateKey, Object payload) {
                outboxTopics.add(topic);
            }
        };

        WalletClientPort walletClient = bearerToken -> walletBalances;

        PortfolioHistoryRepositoryPort historyRepo = new PortfolioHistoryRepositoryPort() {
            @Override
            public PortfolioHistoryItem save(PortfolioHistoryItem item) {
                savedHistory.add(item);
                return item;
            }

            @Override
            public List<PortfolioHistoryItem> findByUserId(UUID uid) {
                return savedHistory.stream().filter(i -> i.userId().equals(uid)).toList();
            }
        };

        service = new PortfolioApplicationService(holdingRepo, marketClient, outbox, walletClient, historyRepo);
    }

    @Test
    void getSummary_computesNetWorthAndAllocationInThb() {
        storedHoldings.add(new Holding(
                userId, "DELTA", "SET", "THB",
                new BigDecimal("100"), BigDecimal.ZERO,
                new BigDecimal("100"), new BigDecimal("500"), Instant.now()
        ));
        storedHoldings.add(new Holding(
                userId, "NVDA", "US", "USD",
                new BigDecimal("10"), BigDecimal.ZERO,
                new BigDecimal("100"), new BigDecimal("50"), Instant.now()
        ));

        quotes.put("DELTA", new MarketPriceClientPort.StockQuote("DELTA", "Delta Electronics", "SET", "THB",
                new BigDecimal("120.0000"), List.of("XD")));
        quotes.put("NVDA", new MarketPriceClientPort.StockQuote("NVDA", "NVIDIA Corp", "US", "USD",
                new BigDecimal("110.0000"), List.of()));
        walletBalances = new WalletClientPort.WalletBalances(
                new BigDecimal("10000"), BigDecimal.ZERO,
                new BigDecimal("200"), BigDecimal.ZERO);

        PortfolioUseCase.PortfolioDashboardSummary summary = service.getSummary(userId, "Bearer test");

        assertEquals(0, new BigDecimal("67500.0000").compareTo(summary.totalNetWorthThb()));
        assertEquals(0, new BigDecimal("45000.0000").compareTo(summary.totalInvestedThb()));
        assertEquals(0, new BigDecimal("5500.0000").compareTo(summary.totalUnrealizedPnlThb()));
        assertEquals(0, new BigDecimal("2250.0000").compareTo(summary.totalRealizedPnlThb()));

        BigDecimal sumPct = summary.assetAllocation().setStocksPercent()
                .add(summary.assetAllocation().usStocksPercent())
                .add(summary.assetAllocation().thbCashPercent())
                .add(summary.assetAllocation().usdCashPercent());
        assertTrue(sumPct.subtract(BigDecimal.valueOf(100)).abs().compareTo(new BigDecimal("0.01")) <= 0);
    }

    @Test
    void getHoldings_filtersByMarketAndIncludesActiveSigns() {
        storedHoldings.add(new Holding(
                userId, "DELTA", "SET", "THB",
                new BigDecimal("100"), BigDecimal.ZERO,
                new BigDecimal("100"), BigDecimal.ZERO, Instant.now()
        ));
        storedHoldings.add(new Holding(
                userId, "AAPL", "US", "USD",
                new BigDecimal("2.5"), BigDecimal.ZERO,
                new BigDecimal("200"), BigDecimal.ZERO, Instant.now()
        ));

        quotes.put("DELTA", new MarketPriceClientPort.StockQuote("DELTA", "Delta", "SET", "THB",
                new BigDecimal("110"), List.of("XD", "T1")));
        quotes.put("AAPL", new MarketPriceClientPort.StockQuote("AAPL", "Apple", "US", "USD",
                new BigDecimal("210"), List.of()));

        assertEquals(2, service.getHoldings(userId, "ALL").size());
        var setOnly = service.getHoldings(userId, "SET");
        assertEquals(1, setOnly.size());
        assertEquals("DELTA", setOnly.getFirst().symbol());
        assertEquals(List.of("XD", "T1"), setOnly.getFirst().activeSigns());

        var usOnly = service.getHoldings(userId, "US");
        assertEquals(1, usOnly.size());
        assertEquals("AAPL", usOnly.getFirst().symbol());
    }

    @Test
    void handleOrderMatched_sellRecordsFeeAndRealizedPnlHistory() {
        UUID orderId = UUID.randomUUID();
        storedHoldings.add(new Holding(
                userId, "PTT", "SET", "THB",
                new BigDecimal("400"), new BigDecimal("100"),
                new BigDecimal("35.0000"), BigDecimal.ZERO, Instant.now()
        ));

        service.handleOrderMatched("evt-1", orderId, userId, "PTT", "SET", "THB",
                "SELL", new BigDecimal("100"), new BigDecimal("40.0000"), new BigDecimal("6.0000"));

        assertEquals(1, savedHistory.size());
        PortfolioHistoryItem saved = savedHistory.getFirst();
        assertEquals("SELL", saved.eventType());
        assertEquals("PTT", saved.symbol());
        assertEquals(0, new BigDecimal("500.0000").compareTo(saved.realizedPnL()));
        assertEquals(0, new BigDecimal("6.0000").compareTo(saved.feeAmount()));
        assertEquals(0, new BigDecimal("0").compareTo(storedHoldings.getFirst().getLockedQuantity()));
        assertEquals(0, new BigDecimal("400").compareTo(storedHoldings.getFirst().getQuantity()));
    }

    @Test
    void handleOrderCreated_andCancelled_lockAndUnlockSharesProperly() {
        UUID orderId = UUID.randomUUID();
        storedHoldings.add(new Holding(
                userId, "DELTA", "SET", "THB",
                new BigDecimal("200"), BigDecimal.ZERO,
                new BigDecimal("150.0000"), BigDecimal.ZERO, Instant.now()
        ));

        service.handleOrderCreated("evt-fail", UUID.randomUUID(), userId, "DELTA", "SET", "THB",
                "SELL", new BigDecimal("300"));
        assertEquals("portfolio.shares-reservation-failed", outboxTopics.getLast());

        service.handleOrderCreated("evt-ok", orderId, userId, "DELTA", "SET", "THB",
                "SELL", new BigDecimal("100"));
        assertEquals("portfolio.shares-reserved", outboxTopics.getLast());
        assertEquals(0, new BigDecimal("100").compareTo(storedHoldings.getFirst().getQuantity()));
        assertEquals(0, new BigDecimal("100").compareTo(storedHoldings.getFirst().getLockedQuantity()));

        service.handleOrderCancelled("evt-cancel", orderId, userId, "DELTA", "SELL", new BigDecimal("100"));
        assertEquals(0, new BigDecimal("200").compareTo(storedHoldings.getFirst().getQuantity()));
        assertEquals(0, new BigDecimal("0").compareTo(storedHoldings.getFirst().getLockedQuantity()));
    }

    @Test
    void getSummary_handlesZeroNetWorthWithoutDivisionByZero() {
        usdThbRate = new BigDecimal("34.0000");
        PortfolioUseCase.PortfolioDashboardSummary summary = service.getSummary(userId, "Bearer test");
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.totalNetWorthThb()));
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.assetAllocation().setStocksPercent()));
    }
}
