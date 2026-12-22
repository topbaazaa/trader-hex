package com.stockapp.market.application.port.out;

import com.stockapp.market.domain.model.StockSign;

import java.util.List;
import java.util.Optional;

public interface StockSignRepositoryPort {
    List<StockSign> findActiveByStockId(Long stockId);
    Optional<StockSign> findById(Long id);
    StockSign save(StockSign sign);
}
