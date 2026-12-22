package com.stockapp.market.application.port.out;

import com.stockapp.market.domain.model.Stock;

import java.util.List;
import java.util.Optional;

public interface StockCachePort {
    void cacheStock(Stock stock);
    Optional<Stock> getCachedStock(String symbol);
    List<String> getTopRankingSymbols(String type, int limit);
}
