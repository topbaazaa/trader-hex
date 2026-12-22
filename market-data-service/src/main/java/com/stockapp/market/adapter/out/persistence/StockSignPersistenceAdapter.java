package com.stockapp.market.adapter.out.persistence;

import com.stockapp.market.application.port.out.StockSignRepositoryPort;
import com.stockapp.market.domain.model.SignCode;
import com.stockapp.market.domain.model.StockSign;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class StockSignPersistenceAdapter implements StockSignRepositoryPort {

    private final SpringDataStockSignRepository repository;

    public StockSignPersistenceAdapter(SpringDataStockSignRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<StockSign> findActiveByStockId(Long stockId) {
        return repository.findByStockIdAndActiveTrueOrderByEffectiveDateDesc(stockId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Optional<StockSign> findById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override
    public StockSign save(StockSign sign) {
        StockSignJpaEntity e = sign.getId() != null
                ? repository.findById(sign.getId()).orElseGet(StockSignJpaEntity::new)
                : new StockSignJpaEntity();
        e.setStockId(sign.getStockId());
        e.setSignCode(sign.getSignCode().name());
        e.setReason(sign.getReason());
        e.setEffectiveDate(sign.getEffectiveDate());
        e.setExpiryDate(sign.getExpiryDate());
        e.setActive(sign.isActive());
        e.setCreatedBy(sign.getCreatedBy());
        e.setCreatedAt(sign.getCreatedAt());
        return toDomain(repository.save(e));
    }

    private StockSign toDomain(StockSignJpaEntity e) {
        return new StockSign(
                e.getId(), e.getStockId(), SignCode.valueOf(e.getSignCode()),
                e.getReason(), e.getEffectiveDate(), e.getExpiryDate(),
                e.isActive(), e.getCreatedBy(), e.getCreatedAt()
        );
    }
}
