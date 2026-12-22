package com.stockapp.market.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SpringDataStockRepository extends JpaRepository<StockJpaEntity, Long> {
    Optional<StockJpaEntity> findBySymbol(String symbol);
    List<StockJpaEntity> findBySymbolContainingIgnoreCaseOrNameContainingIgnoreCase(String symbol, String name);
}
