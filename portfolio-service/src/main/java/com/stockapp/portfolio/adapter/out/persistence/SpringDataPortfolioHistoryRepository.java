package com.stockapp.portfolio.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SpringDataPortfolioHistoryRepository extends JpaRepository<PortfolioHistoryJpaEntity, String> {
    List<PortfolioHistoryJpaEntity> findTop100ByUserIdOrderByOccurredAtDesc(String userId);
}
