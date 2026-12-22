package com.stockapp.market.adapter.out.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.market.application.port.out.MarketChartCachePort;
import com.stockapp.market.domain.model.StockCandle;
import com.stockapp.market.domain.model.StockQuote;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

@Component
public class RedisMarketChartCacheAdapter implements MarketChartCachePort {

    private static final Logger log = LoggerFactory.getLogger(RedisMarketChartCacheAdapter.class);
    private static final String QUOTE_PREFIX = "market:quote:";
    private static final String CANDLES_PREFIX = "market:candles:";
    private static final Duration QUOTE_TTL = Duration.ofSeconds(60);
    private static final Duration CANDLES_TTL = Duration.ofMinutes(5);
    private static final TypeReference<List<StockCandle>> CANDLE_LIST_TYPE = new TypeReference<>() {};

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisMarketChartCacheAdapter(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<StockQuote> getQuote(String symbol) {
        try {
            String raw = redisTemplate.opsForValue().get(QUOTE_PREFIX + symbol);
            if (raw == null || raw.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(raw, StockQuote.class));
        } catch (Exception ex) {
            log.warn("Failed reading cached quote for {}", symbol, ex);
            return Optional.empty();
        }
    }

    @Override
    public void cacheQuote(String symbol, StockQuote quote) {
        try {
            redisTemplate.opsForValue().set(
                    QUOTE_PREFIX + symbol,
                    objectMapper.writeValueAsString(quote),
                    QUOTE_TTL
            );
        } catch (Exception ex) {
            log.warn("Failed caching quote for {}", symbol, ex);
        }
    }

    @Override
    public Optional<List<StockCandle>> getCandles(String symbol, String interval, String range) {
        try {
            String raw = redisTemplate.opsForValue().get(candlesKey(symbol, interval, range));
            if (raw == null || raw.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(raw, CANDLE_LIST_TYPE));
        } catch (Exception ex) {
            log.warn("Failed reading cached candles for {}:{}:{}", symbol, interval, range, ex);
            return Optional.empty();
        }
    }

    @Override
    public void cacheCandles(String symbol, String interval, String range, List<StockCandle> candles) {
        try {
            redisTemplate.opsForValue().set(
                    candlesKey(symbol, interval, range),
                    objectMapper.writeValueAsString(candles),
                    CANDLES_TTL
            );
        } catch (Exception ex) {
            log.warn("Failed caching candles for {}:{}:{}", symbol, interval, range, ex);
        }
    }

    private String candlesKey(String symbol, String interval, String range) {
        return CANDLES_PREFIX + symbol + ":" + interval + ":" + range;
    }
}
