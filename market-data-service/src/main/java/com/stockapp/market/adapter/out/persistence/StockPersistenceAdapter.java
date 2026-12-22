package com.stockapp.market.adapter.out.persistence;

import com.stockapp.market.application.port.out.StockRepositoryPort;
import com.stockapp.market.application.port.out.StockSignRepositoryPort;
import com.stockapp.market.domain.model.Stock;
import com.stockapp.market.domain.model.StockSign;
import com.stockapp.market.domain.model.TradingStatus;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class StockPersistenceAdapter implements StockRepositoryPort {

    private final SpringDataStockRepository repository;
    private final StockSignRepositoryPort signRepository;

    public StockPersistenceAdapter(SpringDataStockRepository repository,
                                   StockSignRepositoryPort signRepository) {
        this.repository = repository;
        this.signRepository = signRepository;
    }

    @Override
    public List<Stock> findAll() {
        return repository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public List<Stock> search(String query) {
        return repository.findBySymbolContainingIgnoreCaseOrNameContainingIgnoreCase(query, query)
                .stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<Stock> findBySymbol(String symbol) {
        return repository.findBySymbol(symbol).map(this::toDomain);
    }

    @Override
    public Stock save(Stock stock) {
        StockJpaEntity entity = stock.getId() != null
                ? repository.findById(stock.getId()).orElseGet(StockJpaEntity::new)
                : repository.findBySymbol(stock.getSymbol()).orElseGet(StockJpaEntity::new);
        entity.setSymbol(stock.getSymbol());
        entity.setName(stock.getName());
        entity.setSector(stock.getSector());
        entity.setAssetType(stock.getAssetType());
        entity.setMarket(stock.getMarket());
        entity.setCurrency(stock.getCurrency());
        entity.setPrice(stock.getPrice());
        entity.setPreviousClose(stock.getPreviousClose());
        entity.setVolume(stock.getVolume());
        entity.setTradingStatus(stock.getTradingStatus().name());
        entity.setCashBalanceOnly(stock.isCashBalanceOnly());
        entity.setShortSellEligible(stock.isShortSellEligible());
        entity.setParValue(stock.getParValue());
        entity.setUpdatedAt(stock.getUpdatedAt());
        return toDomain(repository.save(entity));
    }

    @Override
    public long count() {
        return repository.count();
    }

    private Stock toDomain(StockJpaEntity e) {
        List<StockSign> signs = e.getId() == null ? List.of() : signRepository.findActiveByStockId(e.getId());
        return new Stock(
                e.getId(), e.getSymbol(), e.getName(), e.getSector(), e.getAssetType(),
                e.getMarket(), e.getCurrency(), e.getPrice(), e.getPreviousClose(), e.getVolume(),
                TradingStatus.valueOf(e.getTradingStatus()), e.isCashBalanceOnly(),
                e.isShortSellEligible(), e.getParValue(), e.getVersion(), e.getUpdatedAt(), signs
        );
    }
}
