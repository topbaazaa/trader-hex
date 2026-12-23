package com.stockapp.market.application.service;

import com.stockapp.market.application.port.in.GetMarketChartUseCase;
import com.stockapp.market.application.port.out.ExternalMarketDataPort;
import com.stockapp.market.application.port.out.MarketChartCachePort;
import com.stockapp.market.domain.exception.MarketDomainException;
import com.stockapp.market.domain.model.FxRate;
import com.stockapp.market.domain.model.StockCandle;
import com.stockapp.market.domain.model.StockQuote;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class GetMarketChartApplicationService implements GetMarketChartUseCase {

    private static final Set<String> ALLOWED_INTERVALS = Set.of("1m", "2m", "5m", "15m", "30m", "60m", "1h", "1d", "1wk", "1mo");
    private static final Set<String> ALLOWED_RANGES = Set.of("1d", "5d", "1mo", "3mo", "6mo", "1y", "2y", "5y", "max");

    private final ExternalMarketDataPort externalMarketDataPort;
    private final MarketChartCachePort cachePort;

    public GetMarketChartApplicationService(ExternalMarketDataPort externalMarketDataPort,
                                            MarketChartCachePort cachePort) {
        this.externalMarketDataPort = externalMarketDataPort;
        this.cachePort = cachePort;
    }

    @Override
    public StockQuote getQuote(String symbol) {
        String normalized = normalizeSymbol(symbol);
        return cachePort.getQuote(normalized).orElseGet(() -> {
            StockQuote quote = externalMarketDataPort.fetchQuote(normalized);
            cachePort.cacheQuote(normalized, quote);
            return quote;
        });
    }

    @Override
    public List<StockCandle> getCandles(String symbol, String interval, String range) {
        String normalizedSymbol = normalizeSymbol(symbol);
        String normalizedInterval = (interval == null || interval.isBlank()) ? "1d" : interval.trim().toLowerCase(Locale.ROOT);
        String normalizedRange = (range == null || range.isBlank()) ? "1mo" : range.trim().toLowerCase(Locale.ROOT);

        if (!ALLOWED_INTERVALS.contains(normalizedInterval)) {
            throw new MarketDomainException("INVALID_INTERVAL", "Unsupported interval: " + interval);
        }
        if (!ALLOWED_RANGES.contains(normalizedRange)) {
            throw new MarketDomainException("INVALID_RANGE", "Unsupported range: " + range);
        }

        return cachePort.getCandles(normalizedSymbol, normalizedInterval, normalizedRange).orElseGet(() -> {
            List<StockCandle> candles = externalMarketDataPort.fetchCandles(normalizedSymbol, normalizedInterval, normalizedRange);
            if (!candles.isEmpty()) {
                cachePort.cacheCandles(normalizedSymbol, normalizedInterval, normalizedRange, candles);
            }
            return candles;
        });
    }

    @Override
    public FxRate getFxRate(String pair) {
        String normalized = (pair == null || pair.isBlank()) ? "USDTHB" : pair.trim().toUpperCase(Locale.ROOT);
        return cachePort.getFxRate(normalized).orElseGet(() -> {
            FxRate fetched = externalMarketDataPort.fetchFxRate(normalized);
            cachePort.cacheFxRate(normalized, fetched);
            return fetched;
        });
    }

    private String normalizeSymbol(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            throw new MarketDomainException("INVALID_SYMBOL", "Stock symbol must not be blank");
        }
        return symbol.trim().toUpperCase(Locale.ROOT);
    }
}
