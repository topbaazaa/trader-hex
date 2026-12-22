package com.stockapp.market.adapter.out.persistence;

import com.stockapp.market.application.port.out.WatchlistRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class WatchlistPersistenceAdapter implements WatchlistRepositoryPort {

    private final SpringDataWatchlistRepository repository;

    public WatchlistPersistenceAdapter(SpringDataWatchlistRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<String> findSymbolsByUserId(UUID userId) {
        return repository.findByUserId(userId.toString()).stream()
                .map(WatchlistJpaEntity::getSymbol)
                .toList();
    }

    @Override
    public void add(UUID userId, String symbol) {
        repository.save(new WatchlistJpaEntity(userId.toString(), symbol));
    }

    @Override
    public void remove(UUID userId, String symbol) {
        repository.deleteById(new WatchlistJpaEntity.WatchlistId(userId.toString(), symbol));
    }
}
