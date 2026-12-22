package com.stockapp.portfolio.application.port.out;

import java.math.BigDecimal;
import java.util.Optional;

public interface MarketPriceClientPort {
    Optional<StockQuote> getQuote(String symbol);
    record StockQuote(String symbol, String name, BigDecimal price) {}
}
