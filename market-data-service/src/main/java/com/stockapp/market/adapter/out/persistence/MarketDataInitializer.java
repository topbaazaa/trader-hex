package com.stockapp.market.adapter.out.persistence;

import com.stockapp.market.application.port.out.StockCachePort;
import com.stockapp.market.application.port.out.StockRepositoryPort;
import com.stockapp.market.application.port.out.StockSignRepositoryPort;
import com.stockapp.market.application.port.out.WatchlistRepositoryPort;
import com.stockapp.market.domain.model.SignCode;
import com.stockapp.market.domain.model.Stock;
import com.stockapp.market.domain.model.StockSign;
import com.stockapp.market.domain.model.TradingStatus;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Configuration
public class MarketDataInitializer {

    @Bean
    public ApplicationRunner seedStocks(StockRepositoryPort stockRepository,
                                        StockSignRepositoryPort signRepository,
                                        StockCachePort stockCache,
                                        WatchlistRepositoryPort watchlistRepository) {
        return args -> {
            if (stockRepository.count() == 0) {
                Instant now = Instant.now();
                List<Stock> seeds = List.of(
                        // US stocks & ETFs
                        stock("NVDA", "NVIDIA Corp.", "Semiconductors", "STOCK", "US", "USD", "142.85", "138.20", 48_920_000, TradingStatus.ACTIVE, false, true, "0.0100", now),
                        stock("AAPL", "Apple Inc.", "Technology", "STOCK", "US", "USD", "228.40", "225.10", 34_150_000, TradingStatus.ACTIVE, false, true, "0.0001", now),
                        stock("MSFT", "Microsoft Corp.", "Technology", "STOCK", "US", "USD", "432.60", "435.90", 19_480_000, TradingStatus.ACTIVE, false, true, "0.0001", now),
                        stock("TSLA", "Tesla Inc.", "Automotive", "STOCK", "US", "USD", "256.30", "248.00", 62_100_000, TradingStatus.ACTIVE, false, true, "0.0010", now),
                        stock("AMZN", "Amazon.com Inc.", "E-Commerce", "STOCK", "US", "USD", "209.75", "207.25", 28_640_000, TradingStatus.ACTIVE, false, true, "0.0100", now),
                        stock("SPY", "SPDR S&P 500 ETF", "Index Fund", "ETF", "US", "USD", "584.20", "580.90", 54_700_000, TradingStatus.ACTIVE, false, true, "1.0000", now),
                        stock("QQQ", "Invesco QQQ Trust", "Tech Index ETF", "ETF", "US", "USD", "498.80", "494.15", 38_300_000, TradingStatus.ACTIVE, false, true, "1.0000", now),
                        // Popular Thai stocks (SET / THB) & SET Index
                        stock("DELTA", "Delta Electronics Thailand", "Electronics", "STOCK", "SET", "THB", "177.50", "177.00", 12_300_000, TradingStatus.ACTIVE, false, true, "0.1000", now),
                        stock("PTT", "PTT Public Co.", "Energy", "STOCK", "SET", "THB", "34.75", "35.25", 41_200_000, TradingStatus.ACTIVE, false, true, "1.0000", now),
                        stock("ADVANC", "Advanced Info Service", "Telecom", "STOCK", "SET", "THB", "274.00", "271.00", 9_400_000, TradingStatus.HALT, false, false, "1.0000", now),
                        stock("KBANK", "Kasikornbank PCL", "Banking", "STOCK", "SET", "THB", "152.00", "154.50", 15_900_000, TradingStatus.ACTIVE, true, false, "10.0000", now),
                        stock("BBL", "Bangkok Bank PCL", "Banking", "STOCK", "SET", "THB", "151.50", "150.50", 8_500_000, TradingStatus.ACTIVE, false, true, "10.0000", now),
                        stock("KTB", "Krung Thai Bank PCL", "Banking", "STOCK", "SET", "THB", "21.40", "21.20", 28_400_000, TradingStatus.ACTIVE, false, true, "5.1500", now),
                        stock("AOT", "Airports of Thailand", "Transportation", "STOCK", "SET", "THB", "61.25", "60.50", 22_850_000, TradingStatus.ACTIVE, false, true, "1.0000", now),
                        stock("GULF", "Gulf Energy Development PCL", "Energy", "STOCK", "SET", "THB", "58.75", "58.25", 19_200_000, TradingStatus.ACTIVE, false, true, "1.0000", now),
                        stock("SCB", "SCB X PCL", "Banking", "STOCK", "SET", "THB", "117.00", "116.50", 9_700_000, TradingStatus.ACTIVE, false, true, "10.0000", now),
                        stock("TRUE", "True Corporation PCL", "Telecom", "STOCK", "SET", "THB", "11.80", "11.70", 52_300_000, TradingStatus.ACTIVE, false, true, "4.0000", now),
                        stock("SET", "SET Index", "Index", "INDEX", "SET", "THB", "1400.00", "1395.00", 0, TradingStatus.ACTIVE, false, false, "1.0000", now)
                );
                for (Stock s : seeds) {
                    Stock saved = stockRepository.save(s);
                    if ("DELTA".equals(saved.getSymbol())) {
                        signRepository.save(new StockSign(null, saved.getId(), SignCode.XD, "Dividend ex-date", LocalDate.now(), LocalDate.now().plusDays(7), true, "system", now));
                    } else if ("KBANK".equals(saved.getSymbol())) {
                        signRepository.save(new StockSign(null, saved.getId(), SignCode.T1, "Market surveillance level 1", LocalDate.now(), LocalDate.now().plusDays(21), true, "system", now));
                    } else if ("ADVANC".equals(saved.getSymbol())) {
                        signRepository.save(new StockSign(null, saved.getId(), SignCode.H, "Temporary trading halt", LocalDate.now(), null, true, "system", now));
                    }
                    stockCache.cacheStock(stockRepository.findBySymbol(saved.getSymbol()).orElse(saved));
                }

                UUID demoUser = UUID.fromString("11111111-1111-1111-1111-111111111111");
                watchlistRepository.add(demoUser, "NVDA");
                watchlistRepository.add(demoUser, "AAPL");
                watchlistRepository.add(demoUser, "DELTA");
                watchlistRepository.add(demoUser, "PTT");
            } else {
                stockRepository.findAll().forEach(stockCache::cacheStock);
            }
        };
    }

    private Stock stock(String symbol, String name, String sector, String assetType,
                        String market, String currency, String price, String prevClose, long volume,
                        TradingStatus status, boolean cashOnly, boolean shortEligible,
                        String parValue, Instant now) {
        return new Stock(null, symbol, name, sector, assetType, market, currency,
                new BigDecimal(price), new BigDecimal(prevClose), volume,
                status, cashOnly, shortEligible, new BigDecimal(parValue), 0L, now, List.of());
    }
}
