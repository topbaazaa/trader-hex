package com.stockapp.order.application.port.out;

import com.stockapp.order.domain.model.StockSnapshot;

import java.math.BigDecimal;
import java.util.Optional;

public interface StockSnapshotCachePort {
    Optional<StockSnapshot> getSnapshot(String symbol);
    Optional<BigDecimal> getLiveQuotePrice(String symbol);
}
