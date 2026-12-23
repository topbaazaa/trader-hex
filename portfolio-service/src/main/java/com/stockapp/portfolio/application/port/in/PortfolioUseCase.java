package com.stockapp.portfolio.application.port.in;

import com.stockapp.portfolio.domain.model.PortfolioHistoryItem;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface PortfolioUseCase {
    PortfolioSummary getPortfolio(UUID userId);
    PortfolioDashboardSummary getSummary(UUID userId, String bearerToken);
    List<HoldingView> getHoldings(UUID userId, String market);
    List<PortfolioHistoryItem> getHistory(UUID userId);

    void handleOrderCreated(String eventId, UUID orderId, UUID userId, String symbol,
                            String market, String currency, String side, BigDecimal quantity);
    void handleOrderMatched(String eventId, UUID orderId, UUID userId, String symbol,
                            String market, String currency, String side, BigDecimal quantity, BigDecimal price);
    default void handleOrderMatched(String eventId, UUID orderId, UUID userId, String symbol,
                                    String market, String currency, String side, BigDecimal quantity,
                                    BigDecimal price, BigDecimal feeAmount) {
        handleOrderMatched(eventId, orderId, userId, symbol, market, currency, side, quantity, price);
    }
    void handleOrderCancelled(String eventId, UUID orderId, UUID userId, String symbol,
                              String side, BigDecimal quantity);

    record HoldingView(
            String symbol,
            String name,
            String market,
            String currency,
            BigDecimal quantity,
            BigDecimal lockedQuantity,
            BigDecimal totalQuantity,
            BigDecimal averageCost,
            BigDecimal currentPrice,
            BigDecimal marketValue,
            BigDecimal costBasis,
            BigDecimal unrealizedPnL,
            BigDecimal unrealizedPnLPercent,
            BigDecimal realizedPnL,
            List<String> activeSigns
    ) {
        public HoldingView {
            activeSigns = activeSigns == null ? List.of() : List.copyOf(activeSigns);
        }
    }

    record MarketBucketSummary(
            String market,
            String currency,
            BigDecimal marketValue,
            BigDecimal costBasis,
            BigDecimal unrealizedPnL,
            BigDecimal unrealizedPnLPercent,
            BigDecimal realizedPnL
    ) {}

    record PortfolioSummary(
            BigDecimal totalMarketValue,
            BigDecimal totalCostBasis,
            BigDecimal totalUnrealizedPnL,
            BigDecimal totalUnrealizedPnLPercent,
            BigDecimal usdThbRate,
            MarketBucketSummary thbSummary,
            MarketBucketSummary usdSummary,
            List<HoldingView> holdings
    ) {}

    record AssetAllocation(
            BigDecimal setStocksThb,
            BigDecimal usStocksThb,
            BigDecimal thbCashThb,
            BigDecimal usdCashThb,
            BigDecimal setStocksPercent,
            BigDecimal usStocksPercent,
            BigDecimal thbCashPercent,
            BigDecimal usdCashPercent
    ) {}

    record PortfolioDashboardSummary(
            BigDecimal totalNetWorthThb,
            BigDecimal totalInvestedThb,
            BigDecimal totalUnrealizedPnlThb,
            BigDecimal totalUnrealizedPnlPercent,
            BigDecimal totalRealizedPnlThb,
            BigDecimal thbCashAvailable,
            BigDecimal thbCashLocked,
            BigDecimal usdCashAvailable,
            BigDecimal usdCashLocked,
            BigDecimal usdThbRate,
            MarketBucketSummary thbSummary,
            MarketBucketSummary usdSummary,
            AssetAllocation assetAllocation
    ) {}
}
