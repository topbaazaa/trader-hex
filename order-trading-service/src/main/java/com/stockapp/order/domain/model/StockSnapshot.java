package com.stockapp.order.domain.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Pure Java pre-trade market snapshot synced via Redis key market:stock:{symbol}.
 */
public record StockSnapshot(
        String symbol,
        String market,
        String currency,
        BigDecimal lastPrice,
        String tradingStatus,
        boolean cashBalanceOnly,
        List<String> activeSigns
) {
    public StockSnapshot {
        market = (market == null || market.isBlank()) ? "US" : market.toUpperCase();
        currency = (currency == null || currency.isBlank())
                ? ("SET".equals(market) ? "THB" : "USD")
                : currency.toUpperCase();
        activeSigns = activeSigns == null ? List.of() : List.copyOf(activeSigns);
    }

    public boolean isTradable() {
        return "ACTIVE".equalsIgnoreCase(tradingStatus);
    }

    public boolean isSetMarket() {
        return "SET".equalsIgnoreCase(market);
    }
}
