package com.stockapp.market.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/**
 * Pure Java foreign exchange rate value object (e.g., USD/THB).
 */
public record FxRate(
        String pair,
        BigDecimal rate,
        BigDecimal prevClose,
        Instant updatedAt
) {
    public FxRate {
        rate = scale(rate);
        prevClose = scale(prevClose);
    }

    private static BigDecimal scale(BigDecimal val) {
        return val == null ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP) : val.setScale(4, RoundingMode.HALF_UP);
    }
}
