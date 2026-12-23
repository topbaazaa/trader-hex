package com.stockapp.portfolio.application.service;

import com.stockapp.portfolio.application.port.in.PortfolioUseCase;
import com.stockapp.portfolio.application.port.out.HoldingRepositoryPort;
import com.stockapp.portfolio.application.port.out.MarketPriceClientPort;
import com.stockapp.portfolio.application.port.out.OutboxEventPort;
import com.stockapp.portfolio.application.port.out.PortfolioHistoryRepositoryPort;
import com.stockapp.portfolio.application.port.out.WalletClientPort;
import com.stockapp.portfolio.domain.model.Holding;
import com.stockapp.portfolio.domain.model.PortfolioHistoryItem;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Service
public class PortfolioApplicationService implements PortfolioUseCase {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

    private final HoldingRepositoryPort holdingRepository;
    private final MarketPriceClientPort marketPriceClient;
    private final OutboxEventPort outbox;
    private final WalletClientPort walletClient;
    private final PortfolioHistoryRepositoryPort historyRepository;

    public PortfolioApplicationService(HoldingRepositoryPort holdingRepository,
                                       MarketPriceClientPort marketPriceClient,
                                       OutboxEventPort outbox,
                                       WalletClientPort walletClient,
                                       PortfolioHistoryRepositoryPort historyRepository) {
        this.holdingRepository = holdingRepository;
        this.marketPriceClient = marketPriceClient;
        this.outbox = outbox;
        this.walletClient = walletClient;
        this.historyRepository = historyRepository;
    }

    @Override
    public PortfolioSummary getPortfolio(UUID userId) {
        EvaluatedPortfolio eval = evaluateHoldings(userId);
        BigDecimal usdThbRate = marketPriceClient.getUsdThbRate();

        MarketBucketSummary thbSummary = buildBucket("SET", "THB", eval.thbVal, eval.thbCost, eval.thbRealized);
        MarketBucketSummary usdSummary = buildBucket("US", "USD", eval.usdVal, eval.usdCost, eval.usdRealized);

        BigDecimal totalValueThb = eval.thbVal.add(eval.usdVal.multiply(usdThbRate)).setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalCostThb = eval.thbCost.add(eval.usdCost.multiply(usdThbRate)).setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalPnLThb = totalValueThb.subtract(totalCostThb).setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalPnLPct = pct(totalPnLThb, totalCostThb);

        return new PortfolioSummary(totalValueThb, totalCostThb, totalPnLThb, totalPnLPct,
                usdThbRate, thbSummary, usdSummary, eval.views);
    }

    @Override
    public PortfolioDashboardSummary getSummary(UUID userId, String bearerToken) {
        EvaluatedPortfolio eval = evaluateHoldings(userId);
        BigDecimal usdThbRate = marketPriceClient.getUsdThbRate();
        WalletClientPort.WalletBalances wallets = walletClient.getBalances(bearerToken);

        BigDecimal thbCashAvail = scaleMoney(wallets.thbAvailable());
        BigDecimal thbCashLocked = scaleMoney(wallets.thbLocked());
        BigDecimal usdCashAvail = scaleMoney(wallets.usdAvailable());
        BigDecimal usdCashLocked = scaleMoney(wallets.usdLocked());

        BigDecimal setStocksThb = scaleMoney(eval.thbVal);
        BigDecimal usStocksThb = scaleMoney(eval.usdVal.multiply(usdThbRate));
        BigDecimal thbCashThb = scaleMoney(wallets.thbTotal());
        BigDecimal usdCashThb = scaleMoney(wallets.usdTotal().multiply(usdThbRate));

        BigDecimal totalNetWorthThb = scaleMoney(setStocksThb.add(usStocksThb).add(thbCashThb).add(usdCashThb));
        BigDecimal totalInvestedThb = scaleMoney(eval.thbCost.add(eval.usdCost.multiply(usdThbRate)));
        BigDecimal totalStocksThb = scaleMoney(setStocksThb.add(usStocksThb));
        BigDecimal totalUnrealizedPnlThb = scaleMoney(totalStocksThb.subtract(totalInvestedThb));
        BigDecimal totalUnrealizedPnlPercent = pct(totalUnrealizedPnlThb, totalInvestedThb);
        BigDecimal totalRealizedPnlThb = scaleMoney(eval.thbRealized.add(eval.usdRealized.multiply(usdThbRate)));

        BigDecimal setPct = pct(setStocksThb, totalNetWorthThb);
        BigDecimal usPct = pct(usStocksThb, totalNetWorthThb);
        BigDecimal thbCashPct = pct(thbCashThb, totalNetWorthThb);
        BigDecimal usdCashPct = pct(usdCashThb, totalNetWorthThb);

        AssetAllocation allocation = new AssetAllocation(
                setStocksThb, usStocksThb, thbCashThb, usdCashThb,
                setPct, usPct, thbCashPct, usdCashPct
        );

        MarketBucketSummary thbSummary = buildBucket("SET", "THB", eval.thbVal, eval.thbCost, eval.thbRealized);
        MarketBucketSummary usdSummary = buildBucket("US", "USD", eval.usdVal, eval.usdCost, eval.usdRealized);

        return new PortfolioDashboardSummary(
                totalNetWorthThb,
                totalInvestedThb,
                totalUnrealizedPnlThb,
                totalUnrealizedPnlPercent,
                totalRealizedPnlThb,
                thbCashAvail,
                thbCashLocked,
                usdCashAvail,
                usdCashLocked,
                usdThbRate,
                thbSummary,
                usdSummary,
                allocation
        );
    }

    @Override
    public List<HoldingView> getHoldings(UUID userId, String market) {
        String filter = (market == null || market.isBlank()) ? "ALL" : market.trim().toUpperCase(Locale.ROOT);
        List<HoldingView> views = evaluateHoldings(userId).views;
        if ("ALL".equals(filter)) {
            return views;
        }
        return views.stream()
                .filter(v -> filter.equalsIgnoreCase(v.market()))
                .toList();
    }

    @Override
    public List<PortfolioHistoryItem> getHistory(UUID userId) {
        return historyRepository.findByUserId(userId);
    }

    private EvaluatedPortfolio evaluateHoldings(UUID userId) {
        List<Holding> holdings = holdingRepository.findByUserId(userId);
        List<HoldingView> views = new ArrayList<>();

        BigDecimal thbVal = BigDecimal.ZERO, thbCost = BigDecimal.ZERO, thbRealized = BigDecimal.ZERO;
        BigDecimal usdVal = BigDecimal.ZERO, usdCost = BigDecimal.ZERO, usdRealized = BigDecimal.ZERO;

        for (Holding h : holdings) {
            if (h.getTotalQuantity().compareTo(BigDecimal.ZERO) <= 0 && h.getRealizedPnL().compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }
            var quoteOpt = marketPriceClient.getQuote(h.getSymbol());
            BigDecimal currentPrice = quoteOpt.map(MarketPriceClientPort.StockQuote::price)
                    .orElse(h.getAverageCost());
            String name = quoteOpt.map(MarketPriceClientPort.StockQuote::name)
                    .orElse(h.getSymbol());
            List<String> activeSigns = quoteOpt.map(MarketPriceClientPort.StockQuote::activeSigns)
                    .orElse(List.of());

            BigDecimal totalQty = h.getTotalQuantity();
            BigDecimal marketValue = scaleMoney(currentPrice.multiply(totalQty));
            BigDecimal costBasis = scaleMoney(h.getAverageCost().multiply(totalQty));
            BigDecimal pnl = scaleMoney(marketValue.subtract(costBasis));
            BigDecimal pnlPct = pct(pnl, costBasis);

            if (totalQty.compareTo(BigDecimal.ZERO) > 0) {
                views.add(new HoldingView(
                        h.getSymbol(), name, h.getMarket(), h.getCurrency(),
                        h.getQuantity(), h.getLockedQuantity(), totalQty,
                        h.getAverageCost(), currentPrice, marketValue, costBasis,
                        pnl, pnlPct, h.getRealizedPnL(), activeSigns
                ));
            }

            if ("THB".equalsIgnoreCase(h.getCurrency())) {
                thbVal = thbVal.add(marketValue);
                thbCost = thbCost.add(costBasis);
                thbRealized = thbRealized.add(h.getRealizedPnL());
            } else {
                usdVal = usdVal.add(marketValue);
                usdCost = usdCost.add(costBasis);
                usdRealized = usdRealized.add(h.getRealizedPnL());
            }
        }

        views.sort(Comparator.comparing(HoldingView::marketValue).reversed());
        return new EvaluatedPortfolio(views, thbVal, thbCost, thbRealized, usdVal, usdCost, usdRealized);
    }

    private MarketBucketSummary buildBucket(String market, String currency, BigDecimal val,
                                            BigDecimal cost, BigDecimal realized) {
        BigDecimal pnl = scaleMoney(val.subtract(cost));
        BigDecimal pctVal = pct(pnl, cost);
        return new MarketBucketSummary(
                market, currency,
                scaleMoney(val),
                scaleMoney(cost),
                pnl, pctVal,
                scaleMoney(realized)
        );
    }

    @Override
    @Transactional
    public void handleOrderCreated(String eventId, UUID orderId, UUID userId, String symbol,
                                   String market, String currency, String side, BigDecimal quantity) {
        if (!"SELL".equalsIgnoreCase(side)) {
            return;
        }
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        Holding holding = holdingRepository.findByUserIdAndSymbolForUpdate(userId, symbol)
                .orElseGet(() -> new Holding(userId, symbol, market, currency,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, Instant.now()));
        try {
            holding.lockShares(quantity);
            holdingRepository.save(holding);
            outbox.enqueue("portfolio.shares-reserved", orderId.toString(), Map.of(
                    "eventId", UUID.randomUUID().toString(),
                    "orderId", orderId.toString(),
                    "userId", userId.toString(),
                    "symbol", symbol,
                    "quantity", quantity.setScale(8, RoundingMode.DOWN).toPlainString(),
                    "occurredAt", Instant.now().toString()
            ));
        } catch (IllegalStateException ex) {
            outbox.enqueue("portfolio.shares-reservation-failed", orderId.toString(), Map.of(
                    "eventId", UUID.randomUUID().toString(),
                    "orderId", orderId.toString(),
                    "userId", userId.toString(),
                    "symbol", symbol,
                    "reason", ex.getMessage(),
                    "occurredAt", Instant.now().toString()
            ));
        }
    }

    @Override
    @Transactional
    public void handleOrderMatched(String eventId, UUID orderId, UUID userId, String symbol,
                                   String market, String currency, String side, BigDecimal quantity, BigDecimal price) {
        handleOrderMatched(eventId, orderId, userId, symbol, market, currency, side, quantity, price, ZERO_MONEY);
    }

    @Override
    @Transactional
    public void handleOrderMatched(String eventId, UUID orderId, UUID userId, String symbol,
                                   String market, String currency, String side, BigDecimal quantity,
                                   BigDecimal price, BigDecimal feeAmount) {
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        Holding holding = holdingRepository.findByUserIdAndSymbolForUpdate(userId, symbol)
                .orElseGet(() -> new Holding(userId, symbol, market, currency,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, Instant.now()));
        boolean isBuy = "BUY".equalsIgnoreCase(side);
        BigDecimal tradeRealized = null;
        if (isBuy) {
            holding.addBoughtShares(quantity, price);
        } else {
            BigDecimal soldQty = quantity.min(holding.getLockedQuantity());
            tradeRealized = scaleMoney(price.subtract(holding.getAverageCost()).multiply(soldQty));
            holding.settleSoldShares(quantity, price);
        }
        holdingRepository.save(holding);

        String resolvedMarket = holding.getMarket();
        String resolvedCurrency = holding.getCurrency();
        String qtyText = "SET".equalsIgnoreCase(resolvedMarket)
                ? quantity.setScale(0, RoundingMode.DOWN).toPlainString()
                : quantity.stripTrailingZeros().toPlainString();
        String desc = (isBuy ? "Buy " : "Sell ") + qtyText + " " + symbol + " @ " + scaleMoney(price).toPlainString() + " " + resolvedCurrency;
        historyRepository.save(new PortfolioHistoryItem(
                UUID.randomUUID(),
                userId,
                isBuy ? "BUY" : "SELL",
                symbol,
                resolvedMarket,
                resolvedCurrency,
                quantity.setScale(8, RoundingMode.DOWN),
                scaleMoney(price),
                scaleMoney(feeAmount),
                tradeRealized,
                orderId.toString(),
                desc,
                Instant.now()
        ));
    }

    @Override
    @Transactional
    public void handleOrderCancelled(String eventId, UUID orderId, UUID userId, String symbol,
                                     String side, BigDecimal quantity) {
        if (!"SELL".equalsIgnoreCase(side)) {
            return;
        }
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        holdingRepository.findByUserIdAndSymbolForUpdate(userId, symbol).ifPresent(holding -> {
            holding.unlockShares(quantity);
            holdingRepository.save(holding);
        });
    }

    private static BigDecimal scaleMoney(BigDecimal val) {
        return val == null ? ZERO_MONEY : val.setScale(4, RoundingMode.HALF_UP);
    }

    private static BigDecimal pct(BigDecimal num, BigDecimal den) {
        if (den == null || den.compareTo(BigDecimal.ZERO) == 0) {
            return ZERO_MONEY;
        }
        return num.multiply(HUNDRED).divide(den, 4, RoundingMode.HALF_UP);
    }

    private record EvaluatedPortfolio(
            List<HoldingView> views,
            BigDecimal thbVal,
            BigDecimal thbCost,
            BigDecimal thbRealized,
            BigDecimal usdVal,
            BigDecimal usdCost,
            BigDecimal usdRealized
    ) {}
}
