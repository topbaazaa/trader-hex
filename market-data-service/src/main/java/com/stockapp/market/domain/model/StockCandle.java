package com.stockapp.market.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure Java OHLCV candlestick value object. Timestamp is Unix epoch seconds.
 */
public record StockCandle(
        long time,
        BigDecimal open,
        BigDecimal high,
        BigDecimal low,
        BigDecimal close,
        long volume
) {
    public StockCandle {
        open = scale(open);
        high = scale(high);
        low = scale(low);
        close = scale(close);
        volume = Math.max(0L, volume);
    }

    private static BigDecimal scale(BigDecimal val) {
        return val == null ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP) : val.setScale(4, RoundingMode.HALF_UP);
    }
}
