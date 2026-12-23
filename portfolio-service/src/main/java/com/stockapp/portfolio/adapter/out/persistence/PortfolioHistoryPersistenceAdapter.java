package com.stockapp.portfolio.adapter.out.persistence;

import com.stockapp.portfolio.application.port.out.PortfolioHistoryRepositoryPort;
import com.stockapp.portfolio.domain.model.PortfolioHistoryItem;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class PortfolioHistoryPersistenceAdapter implements PortfolioHistoryRepositoryPort {

    private final SpringDataPortfolioHistoryRepository repository;

    public PortfolioHistoryPersistenceAdapter(SpringDataPortfolioHistoryRepository repository) {
        this.repository = repository;
    }

    @Override
    public PortfolioHistoryItem save(PortfolioHistoryItem item) {
        PortfolioHistoryJpaEntity e = new PortfolioHistoryJpaEntity();
        e.setId(item.id().toString());
        e.setUserId(item.userId().toString());
        e.setEventType(item.eventType());
        e.setSymbol(item.symbol());
        e.setMarket(item.market());
        e.setCurrency(item.currency());
        e.setQuantity(item.quantity());
        e.setPrice(item.price());
        e.setFeeAmount(item.feeAmount());
        e.setRealizedPnL(item.realizedPnL());
        e.setReferenceId(item.referenceId());
        e.setDescription(item.description());
        e.setOccurredAt(item.occurredAt());
        PortfolioHistoryJpaEntity saved = repository.save(e);
        return toDomain(saved);
    }

    @Override
    public List<PortfolioHistoryItem> findByUserId(UUID userId) {
        return repository.findTop100ByUserIdOrderByOccurredAtDesc(userId.toString()).stream()
                .map(this::toDomain)
                .toList();
    }

    private PortfolioHistoryItem toDomain(PortfolioHistoryJpaEntity e) {
        return new PortfolioHistoryItem(
                UUID.fromString(e.getId()), UUID.fromString(e.getUserId()),
                e.getEventType(), e.getSymbol(), e.getMarket(), e.getCurrency(),
                e.getQuantity(), e.getPrice(), e.getFeeAmount(), e.getRealizedPnL(),
                e.getReferenceId(), e.getDescription(), e.getOccurredAt()
        );
    }
}
