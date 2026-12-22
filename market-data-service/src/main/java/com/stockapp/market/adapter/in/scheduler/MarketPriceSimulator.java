package com.stockapp.market.adapter.in.scheduler;

import com.stockapp.market.application.port.out.StockCachePort;
import com.stockapp.market.application.port.out.StockRepositoryPort;
import com.stockapp.market.domain.model.Stock;
import com.stockapp.market.domain.model.TradingStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Random;

@Component
public class MarketPriceSimulator {

    private final StockRepositoryPort stockRepository;
    private final StockCachePort stockCache;
    private final Random random = new Random();

    public MarketPriceSimulator(StockRepositoryPort stockRepository, StockCachePort stockCache) {
        this.stockRepository = stockRepository;
        this.stockCache = stockCache;
    }

    @Scheduled(fixedDelay = 5000, initialDelay = 8000)
    public void simulateTick() {
        List<Stock> stocks = stockRepository.findAll();
        Instant now = Instant.now();
        for (Stock stock : stocks) {
            if (stock.getTradingStatus() != TradingStatus.ACTIVE) {
                continue;
            }
            double pctMove = (random.nextDouble() - 0.495) * 0.008;
            BigDecimal nextPrice = stock.getPrice()
                    .multiply(BigDecimal.valueOf(1.0 + pctMove))
                    .setScale(4, RoundingMode.HALF_UP);
            long addVol = 1_500L + random.nextInt(18_000);
            stock.applyTick(nextPrice, addVol, now);
            stockCache.cacheStock(stockRepository.save(stock));
        }
    }
}
