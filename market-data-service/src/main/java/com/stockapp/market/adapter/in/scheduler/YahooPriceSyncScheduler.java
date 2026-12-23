package com.stockapp.market.adapter.in.scheduler;

import com.stockapp.market.application.port.in.GetMarketChartUseCase;
import com.stockapp.market.application.port.out.StockCachePort;
import com.stockapp.market.application.port.out.StockRepositoryPort;
import com.stockapp.market.domain.model.Stock;
import com.stockapp.market.domain.model.StockQuote;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Periodically synchronizes all listed stocks in MySQL and Redis (hash, JSON snapshot, ZSET rankings)
 * with real quotes from Yahoo Finance via GetMarketChartUseCase (Redis-cached).
 */
@Component
public class YahooPriceSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(YahooPriceSyncScheduler.class);

    private final StockRepositoryPort stockRepository;
    private final StockCachePort stockCache;
    private final GetMarketChartUseCase marketChartUseCase;

    public YahooPriceSyncScheduler(StockRepositoryPort stockRepository,
                                   StockCachePort stockCache,
                                   GetMarketChartUseCase marketChartUseCase) {
        this.stockRepository = stockRepository;
        this.stockCache = stockCache;
        this.marketChartUseCase = marketChartUseCase;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 2_000)
    public void syncPrices() {
        try {
            marketChartUseCase.getFxRate("USDTHB");
        } catch (Exception ex) {
            log.warn("Skipping USDTHB FX sync: {}", ex.getMessage());
        }

        List<Stock> stocks = stockRepository.findAll();
        int updated = 0;
        for (Stock stock : stocks) {
            try {
                StockQuote quote = marketChartUseCase.getQuote(stock.getSymbol());
                stock.syncExternalQuote(quote.lastPrice(), quote.prevClose(), Instant.now());
                Stock saved = stockRepository.save(stock);
                stockCache.cacheStock(saved);
                updated++;
                Thread.sleep(150L);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception ex) {
                log.warn("Skipping Yahoo sync for {}: {}", stock.getSymbol(), ex.getMessage());
            }
        }
        log.info("Yahoo Finance price sync completed: {}/{} stocks updated", updated, stocks.size());
    }
}
