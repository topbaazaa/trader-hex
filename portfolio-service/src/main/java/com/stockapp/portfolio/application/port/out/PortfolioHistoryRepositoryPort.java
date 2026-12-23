package com.stockapp.portfolio.application.port.out;

import com.stockapp.portfolio.domain.model.PortfolioHistoryItem;

import java.util.List;
import java.util.UUID;

public interface PortfolioHistoryRepositoryPort {
    PortfolioHistoryItem save(PortfolioHistoryItem item);
    List<PortfolioHistoryItem> findByUserId(UUID userId);
}
