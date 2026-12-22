package com.stockapp.order.domain.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Pure Java pre-trade market snapshot synced via Redis key market:stock:{symbol}.
 */
public record StockSnapshot(
        String symbol,
        BigDecimal lastPrice,
        String tradingStatus,
        boolean cashBalanceOnly,
        List<String> activeSigns
) {
    public StockSnapshot {
        activeSigns = activeSigns == null ? List.of() : List.copyOf(activeSigns);
    }

    public boolean isTradable() {
        return "ACTIVE".equalsIgnoreCase(tradingStatus);
    }
}
