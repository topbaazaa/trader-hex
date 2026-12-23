package com.stockapp.portfolio.application.port.out;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface MarketPriceClientPort {
    Optional<StockQuote> getQuote(String symbol);
    BigDecimal getUsdThbRate();

    record StockQuote(String symbol, String name, String market, String currency,
                      BigDecimal price, List<String> activeSigns) {
        public StockQuote {
            activeSigns = activeSigns == null ? List.of() : List.copyOf(activeSigns);
        }
    }
}
