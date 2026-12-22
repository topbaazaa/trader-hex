package com.stockapp.order.application.port.out;

import com.stockapp.order.domain.model.StockSnapshot;

import java.util.Optional;

public interface StockSnapshotCachePort {
    Optional<StockSnapshot> getSnapshot(String symbol);
}
