package com.stockapp.market.application.port.out;

import com.stockapp.market.domain.model.FxRate;
import com.stockapp.market.domain.model.StockCandle;
import com.stockapp.market.domain.model.StockQuote;

import java.util.List;

public interface ExternalMarketDataPort {
    StockQuote fetchQuote(String symbol);
    List<StockCandle> fetchCandles(String symbol, String interval, String range);
    FxRate fetchFxRate(String pair);
}
