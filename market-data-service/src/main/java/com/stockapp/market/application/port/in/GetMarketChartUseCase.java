package com.stockapp.market.application.port.in;

import com.stockapp.market.domain.model.StockCandle;
import com.stockapp.market.domain.model.StockQuote;

import java.util.List;

public interface GetMarketChartUseCase {
    StockQuote getQuote(String symbol);
    List<StockCandle> getCandles(String symbol, String interval, String range);
}
