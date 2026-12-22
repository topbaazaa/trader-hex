package com.stockapp.market.application.port.out;

import com.stockapp.market.domain.model.Stock;

import java.util.List;
import java.util.Optional;

public interface StockRepositoryPort {
    List<Stock> findAll();
    List<Stock> search(String query);
    Optional<Stock> findBySymbol(String symbol);
    Stock save(Stock stock);
    long count();
}
