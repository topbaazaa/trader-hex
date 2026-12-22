package com.stockapp.market.application.service;

import com.stockapp.market.application.port.in.MarketDataUseCase;
import com.stockapp.market.application.port.out.StockCachePort;
import com.stockapp.market.application.port.out.StockRepositoryPort;
import com.stockapp.market.application.port.out.StockSignRepositoryPort;
import com.stockapp.market.application.port.out.WatchlistRepositoryPort;
import com.stockapp.market.domain.exception.MarketDomainException;
import com.stockapp.market.domain.model.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class MarketDataApplicationService implements MarketDataUseCase {

    private final StockRepositoryPort stockRepository;
    private final StockSignRepositoryPort signRepository;
    private final StockCachePort stockCache;
    private final WatchlistRepositoryPort watchlistRepository;

    public MarketDataApplicationService(StockRepositoryPort stockRepository,
                                        StockSignRepositoryPort signRepository,
                                        StockCachePort stockCache,
                                        WatchlistRepositoryPort watchlistRepository) {
        this.stockRepository = stockRepository;
        this.signRepository = signRepository;
        this.stockCache = stockCache;
        this.watchlistRepository = watchlistRepository;
    }

    @Override
    public List<Stock> listStocks(String query) {
        if (query == null || query.isBlank()) {
            return stockRepository.findAll();
        }
        return stockRepository.search(query.trim());
    }

    @Override
    public Stock getStock(String symbol) {
        String upper = symbol.trim().toUpperCase(Locale.ROOT);
        return stockCache.getCachedStock(upper)
                .or(() -> stockRepository.findBySymbol(upper).map(s -> {
                    stockCache.cacheStock(s);
                    return s;
                }))
                .orElseThrow(() -> new MarketDomainException("STOCK_NOT_FOUND", "Stock symbol not found: " + upper));
    }

    @Override
    public List<PricePoint> getHistory(String symbol, String timeframe) {
        Stock stock = getStock(symbol);
        int points = switch (timeframe == null ? "1D" : timeframe.toUpperCase(Locale.ROOT)) {
            case "1W" -> 28;
            case "1M" -> 30;
            case "1Y" -> 52;
            default -> 32;
        };
        long stepSeconds = switch (timeframe == null ? "1D" : timeframe.toUpperCase(Locale.ROOT)) {
            case "1W" -> 6 * 3600L;
            case "1M" -> 24 * 3600L;
            case "1Y" -> 7 * 24 * 3600L;
            default -> 15 * 60L;
        };

        Random rng = new Random(stock.getSymbol().hashCode() * 31L + points);
        List<PricePoint> result = new ArrayList<>(points);
        BigDecimal current = stock.getPreviousClose();
        BigDecimal target = stock.getPrice();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MINUTES);

        for (int i = 0; i < points; i++) {
            Instant t = now.minusSeconds((long) (points - 1 - i) * stepSeconds);
            double progress = (double) i / Math.max(1, points - 1);
            double drift = (target.doubleValue() - current.doubleValue()) * (0.18 + progress * 0.25);
            double volatility = stock.getPreviousClose().doubleValue() * 0.008;
            double noise = (rng.nextDouble() - 0.5) * 2.0 * volatility;

            BigDecimal open = current;
            BigDecimal close = (i == points - 1)
                    ? target
                    : BigDecimal.valueOf(Math.max(0.01, open.doubleValue() + drift + noise))
                            .setScale(4, RoundingMode.HALF_UP);
            BigDecimal spread = BigDecimal.valueOf(Math.abs(rng.nextDouble() * volatility * 0.8))
                    .setScale(4, RoundingMode.HALF_UP);
            BigDecimal high = open.max(close).add(spread);
            BigDecimal low = open.min(close).subtract(spread).max(new BigDecimal("0.0100"));
            long vol = 5000L + rng.nextInt(45000);

            result.add(new PricePoint(t, open, high, low, close, vol));
            current = close;
        }
        return result;
    }

    @Override
    public List<Stock> getRankings(String type, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 20));
        String rankingType = (type == null ? "gainers" : type.toLowerCase(Locale.ROOT));
        List<String> symbols = stockCache.getTopRankingSymbols(rankingType, safeLimit);
        if (!symbols.isEmpty()) {
            List<Stock> ranked = new ArrayList<>();
            for (String s : symbols) {
                stockCache.getCachedStock(s)
                        .or(() -> stockRepository.findBySymbol(s))
                        .ifPresent(ranked::add);
            }
            if (!ranked.isEmpty()) {
                return ranked;
            }
        }
        List<Stock> all = new ArrayList<>(stockRepository.findAll());
        Comparator<Stock> comparator = switch (rankingType) {
            case "losers" -> Comparator.comparing(Stock::getChangePercent);
            case "volume" -> Comparator.comparingLong(Stock::getVolume).reversed();
            default -> Comparator.comparing(Stock::getChangePercent).reversed();
        };
        all.sort(comparator);
        return all.subList(0, Math.min(safeLimit, all.size()));
    }

    @Override
    @Transactional
    public Stock updateStockState(String symbol, TradingStatus tradingStatus, Boolean cashBalanceOnly,
                                  Boolean shortSellEligible, BigDecimal parValue) {
        String upper = symbol.trim().toUpperCase(Locale.ROOT);
        Stock stock = stockRepository.findBySymbol(upper)
                .orElseThrow(() -> new MarketDomainException("STOCK_NOT_FOUND", "Stock not found: " + upper));
        stock.updateTradingState(tradingStatus, cashBalanceOnly, shortSellEligible, parValue);
        Stock saved = stockRepository.save(stock);
        stockCache.cacheStock(saved);
        return saved;
    }

    @Override
    public List<StockSign> getActiveSigns(String symbol) {
        String upper = symbol.trim().toUpperCase(Locale.ROOT);
        Stock stock = stockRepository.findBySymbol(upper)
                .orElseThrow(() -> new MarketDomainException("STOCK_NOT_FOUND", "Stock not found: " + upper));
        return signRepository.findActiveByStockId(stock.getId());
    }

    @Override
    @Transactional
    public StockSign addSign(String symbol, SignCode signCode, String reason,
                             LocalDate effectiveDate, LocalDate expiryDate, String createdBy) {
        String upper = symbol.trim().toUpperCase(Locale.ROOT);
        Stock stock = stockRepository.findBySymbol(upper)
                .orElseThrow(() -> new MarketDomainException("STOCK_NOT_FOUND", "Stock not found: " + upper));

        StockSign newSign = signRepository.save(new StockSign(
                null,
                stock.getId(),
                signCode,
                (reason == null || reason.isBlank()) ? "Posted by admin" : reason.trim(),
                effectiveDate == null ? LocalDate.now() : effectiveDate,
                expiryDate,
                true,
                createdBy == null ? "admin" : createdBy,
                Instant.now()
        ));

        stock.applySignRulesOnPost(signCode);
        Stock updated = stockRepository.save(stock);
        stockCache.cacheStock(updated);
        return newSign;
    }

    @Override
    @Transactional
    public Stock removeSign(String symbol, Long signId) {
        String upper = symbol.trim().toUpperCase(Locale.ROOT);
        Stock stock = stockRepository.findBySymbol(upper)
                .orElseThrow(() -> new MarketDomainException("STOCK_NOT_FOUND", "Stock not found: " + upper));

        StockSign sign = signRepository.findById(signId)
                .orElseThrow(() -> new MarketDomainException("SIGN_NOT_FOUND", "Stock sign not found: " + signId));
        if (!Objects.equals(sign.getStockId(), stock.getId())) {
            throw new MarketDomainException("SIGN_MISMATCH", "Sign does not belong to symbol " + upper);
        }

        sign.deactivate();
        signRepository.save(sign);

        List<StockSign> remaining = signRepository.findActiveByStockId(stock.getId());
        stock.recalculateFlagsFromActiveSigns(remaining);
        Stock updated = stockRepository.save(stock);
        stockCache.cacheStock(updated);
        return updated;
    }

    @Override
    public List<Stock> getWatchlist(UUID userId) {
        return watchlistRepository.findSymbolsByUserId(userId).stream()
                .map(sym -> stockCache.getCachedStock(sym).or(() -> stockRepository.findBySymbol(sym)))
                .flatMap(Optional::stream)
                .toList();
    }

    @Override
    @Transactional
    public void addToWatchlist(UUID userId, String symbol) {
        String upper = symbol.trim().toUpperCase(Locale.ROOT);
        getStock(upper);
        watchlistRepository.add(userId, upper);
    }

    @Override
    @Transactional
    public void removeFromWatchlist(UUID userId, String symbol) {
        watchlistRepository.remove(userId, symbol.trim().toUpperCase(Locale.ROOT));
    }
}
