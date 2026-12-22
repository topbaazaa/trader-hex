package com.stockapp.portfolio.application.port.out;

import com.stockapp.portfolio.domain.model.Holding;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HoldingRepositoryPort {
    List<Holding> findByUserId(UUID userId);
    Optional<Holding> findByUserIdAndSymbolForUpdate(UUID userId, String symbol);
    Holding save(Holding holding);
}
