package com.stockapp.portfolio.adapter.out.persistence;

import com.stockapp.portfolio.application.port.out.HoldingRepositoryPort;
import com.stockapp.portfolio.domain.model.Holding;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class HoldingPersistenceAdapter implements HoldingRepositoryPort {

    private final SpringDataHoldingRepository repository;

    public HoldingPersistenceAdapter(SpringDataHoldingRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Holding> findByUserId(UUID userId) {
        return repository.findByUserIdOrderBySymbolAsc(userId.toString()).stream()
                .map(this::toDomain).toList();
    }

    @Override
    public Optional<Holding> findByUserIdAndSymbolForUpdate(UUID userId, String symbol) {
        return repository.findByUserIdAndSymbolForUpdate(userId.toString(), symbol)
                .map(this::toDomain);
    }

    @Override
    public Holding save(Holding holding) {
        HoldingJpaEntity e = repository.findById(
                new HoldingJpaEntity.HoldingId(holding.getUserId().toString(), holding.getSymbol()))
                .orElseGet(HoldingJpaEntity::new);
        e.setUserId(holding.getUserId().toString());
        e.setSymbol(holding.getSymbol());
        e.setMarket(holding.getMarket());
        e.setCurrency(holding.getCurrency());
        e.setQuantity(holding.getQuantity());
        e.setLockedQuantity(holding.getLockedQuantity());
        e.setAverageCost(holding.getAverageCost());
        e.setRealizedPnL(holding.getRealizedPnL());
        e.setUpdatedAt(holding.getUpdatedAt());
        return toDomain(repository.save(e));
    }

    private Holding toDomain(HoldingJpaEntity e) {
        return new Holding(
                UUID.fromString(e.getUserId()), e.getSymbol(),
                e.getMarket(), e.getCurrency(),
                e.getQuantity(), e.getLockedQuantity(),
                e.getAverageCost(), e.getRealizedPnL(), e.getUpdatedAt()
        );
    }
}
