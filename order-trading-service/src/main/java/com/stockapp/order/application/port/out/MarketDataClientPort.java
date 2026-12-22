package com.stockapp.order.application.port.out;

import com.stockapp.order.domain.model.StockSnapshot;

public interface MarketDataClientPort {
    StockSnapshot getStockSnapshot(String symbol);
}
