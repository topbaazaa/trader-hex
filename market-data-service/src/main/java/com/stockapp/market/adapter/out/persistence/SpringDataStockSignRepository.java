package com.stockapp.market.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SpringDataStockSignRepository extends JpaRepository<StockSignJpaEntity, Long> {
    List<StockSignJpaEntity> findByStockIdAndActiveTrueOrderByEffectiveDateDesc(Long stockId);
}
