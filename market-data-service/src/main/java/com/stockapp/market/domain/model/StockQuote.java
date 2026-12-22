package com.stockapp.market.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure Java real-time/delayed quote value object fetched from an external market provider.
 */
public record StockQuote(
        String symbol,
        BigDecimal lastPrice,
        BigDecimal prevClose,
        BigDecimal change,
        BigDecimal changePercent,
        String currency
) {
    public static StockQuote of(String symbol, BigDecimal lastPrice, BigDecimal prevClose, String currency) {
        BigDecimal last = scale(lastPrice);
        BigDecimal prev = scale(prevClose);
        BigDecimal change = last.subtract(prev).setScale(4, RoundingMode.HALF_UP);
        BigDecimal changePct = prev.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
                : change.multiply(BigDecimal.valueOf(100)).divide(prev, 4, RoundingMode.HALF_UP);
        return new StockQuote(symbol, last, prev, change, changePct, currency == null ? "USD" : currency);
    }

    private static BigDecimal scale(BigDecimal val) {
        return val == null ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP) : val.setScale(4, RoundingMode.HALF_UP);
    }
}
