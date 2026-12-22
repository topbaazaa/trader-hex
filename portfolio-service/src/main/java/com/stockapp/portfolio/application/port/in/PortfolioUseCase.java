package com.stockapp.portfolio.application.port.in;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface PortfolioUseCase {
    PortfolioSummary getPortfolio(UUID userId);
    void handleOrderCreated(String eventId, UUID orderId, UUID userId, String symbol, String side, BigDecimal quantity);
    void handleOrderMatched(String eventId, UUID orderId, UUID userId, String symbol, String side, BigDecimal quantity, BigDecimal price);
    void handleOrderCancelled(String eventId, UUID orderId, UUID userId, String symbol, String side, BigDecimal quantity);

    record HoldingView(
            String symbol,
            String name,
            BigDecimal quantity,
            BigDecimal lockedQuantity,
            BigDecimal totalQuantity,
            BigDecimal averageCost,
            BigDecimal currentPrice,
            BigDecimal marketValue,
            BigDecimal costBasis,
            BigDecimal unrealizedPnL,
            BigDecimal unrealizedPnLPercent
    ) {}

    record PortfolioSummary(
            BigDecimal totalMarketValue,
            BigDecimal totalCostBasis,
            BigDecimal totalUnrealizedPnL,
            BigDecimal totalUnrealizedPnLPercent,
            List<HoldingView> holdings
    ) {}
}
