package com.stockapp.market.application.port.out;

import com.stockapp.market.domain.model.FxRate;
import com.stockapp.market.domain.model.StockCandle;
import com.stockapp.market.domain.model.StockQuote;

import java.util.List;
import java.util.Optional;

public interface MarketChartCachePort {
    Optional<StockQuote> getQuote(String symbol);
    void cacheQuote(String symbol, StockQuote quote);
    Optional<List<StockCandle>> getCandles(String symbol, String interval, String range);
    void cacheCandles(String symbol, String interval, String range, List<StockCandle> candles);
    Optional<FxRate> getFxRate(String pair);
    void cacheFxRate(String pair, FxRate fxRate);
}
