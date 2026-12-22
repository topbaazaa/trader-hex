package com.stockapp.market.adapter.out.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.market.application.port.out.StockCachePort;
import com.stockapp.market.domain.model.SignCode;
import com.stockapp.market.domain.model.Stock;
import com.stockapp.market.domain.model.StockSign;
import com.stockapp.market.domain.model.TradingStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Component
public class RedisStockCacheAdapter implements StockCachePort {

    private static final Logger log = LoggerFactory.getLogger(RedisStockCacheAdapter.class);
    private static final String PRICE_KEY_PREFIX = "stock:price:";
    private static final String MARKET_JSON_PREFIX = "market:stock:";
    private static final String RANK_GAINERS = "ranking:gainers";
    private static final String RANK_VOLUME = "ranking:volume";
    private static final Duration CACHE_TTL = Duration.ofHours(24);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisStockCacheAdapter(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void cacheStock(Stock stock) {
        List<String> activeSignCodes = stock.getActiveSignCodes();

        // 1. Canonical JSON snapshot at market:stock:{symbol} for pre-trade validation
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("symbol", stock.getSymbol());
            snapshot.put("market", stock.getMarket());
            snapshot.put("currency", stock.getCurrency());
            snapshot.put("lastPrice", stock.getPrice());
            snapshot.put("tradingStatus", stock.getTradingStatus().name());
            snapshot.put("cashBalanceOnly", stock.isCashBalanceOnly());
            snapshot.put("shortSellEligible", stock.isShortSellEligible());
            snapshot.put("parValue", stock.getParValue());
            snapshot.put("activeSigns", activeSignCodes);
            snapshot.put("updatedAt", stock.getUpdatedAt().toString());
            redisTemplate.opsForValue().set(
                    MARKET_JSON_PREFIX + stock.getSymbol(),
                    objectMapper.writeValueAsString(snapshot),
                    CACHE_TTL
            );
        } catch (JsonProcessingException ex) {
            log.warn("Failed serializing market:stock:{} JSON snapshot", stock.getSymbol(), ex);
        }

        // 2. Legacy Hash at stock:price:{symbol} for full market quote retrieval
        String key = PRICE_KEY_PREFIX + stock.getSymbol();
        Map<String, String> fields = new HashMap<>();
        fields.put("id", stock.getId() == null ? "" : String.valueOf(stock.getId()));
        fields.put("symbol", stock.getSymbol());
        fields.put("name", stock.getName());
        fields.put("sector", stock.getSector());
        fields.put("assetType", stock.getAssetType());
        fields.put("market", stock.getMarket());
        fields.put("currency", stock.getCurrency());
        fields.put("price", stock.getPrice().toPlainString());
        fields.put("previousClose", stock.getPreviousClose().toPlainString());
        fields.put("volume", String.valueOf(stock.getVolume()));
        fields.put("tradingStatus", stock.getTradingStatus().name());
        fields.put("cashBalanceOnly", String.valueOf(stock.isCashBalanceOnly()));
        fields.put("shortSellEligible", String.valueOf(stock.isShortSellEligible()));
        fields.put("parValue", stock.getParValue().toPlainString());
        fields.put("version", String.valueOf(stock.getVersion()));
        fields.put("activeSigns", String.join(",", activeSignCodes));
        fields.put("updatedAt", stock.getUpdatedAt().toString());
        redisTemplate.opsForHash().putAll(key, fields);
        redisTemplate.expire(key, CACHE_TTL);

        // 3. Real-time Sorted Set ranking boards
        redisTemplate.opsForZSet().add(RANK_GAINERS, stock.getSymbol(), stock.getChangePercent().doubleValue());
        redisTemplate.opsForZSet().add(RANK_VOLUME, stock.getSymbol(), stock.getVolume());
    }

    @Override
    public Optional<Stock> getCachedStock(String symbol) {
        Map<Object, Object> data = redisTemplate.opsForHash().entries(PRICE_KEY_PREFIX + symbol);
        if (data == null || data.isEmpty() || !data.containsKey("price") || !data.containsKey("tradingStatus")) {
            return Optional.empty();
        }
        try {
            String rawId = String.valueOf(data.getOrDefault("id", ""));
            Long id = rawId.isBlank() ? null : Long.parseLong(rawId);
            String signsCsv = String.valueOf(data.getOrDefault("activeSigns", ""));
            List<StockSign> signs = signsCsv.isBlank()
                    ? List.of()
                    : Arrays.stream(signsCsv.split(","))
                            .filter(s -> !s.isBlank())
                            .map(code -> new StockSign(null, id, SignCode.valueOf(code), "",
                                    LocalDate.now(), null, true, "cache", Instant.now()))
                            .toList();

            return Optional.of(new Stock(
                    id,
                    String.valueOf(data.get("symbol")),
                    String.valueOf(data.get("name")),
                    String.valueOf(data.get("sector")),
                    String.valueOf(data.get("assetType")),
                    String.valueOf(data.getOrDefault("market", "US")),
                    String.valueOf(data.get("currency")),
                    new BigDecimal(String.valueOf(data.get("price"))),
                    new BigDecimal(String.valueOf(data.get("previousClose"))),
                    Long.parseLong(String.valueOf(data.get("volume"))),
                    TradingStatus.valueOf(String.valueOf(data.get("tradingStatus"))),
                    Boolean.parseBoolean(String.valueOf(data.getOrDefault("cashBalanceOnly", "false"))),
                    Boolean.parseBoolean(String.valueOf(data.getOrDefault("shortSellEligible", "true"))),
                    new BigDecimal(String.valueOf(data.getOrDefault("parValue", "1.0000"))),
                    Long.parseLong(String.valueOf(data.getOrDefault("version", "0"))),
                    Instant.parse(String.valueOf(data.get("updatedAt"))),
                    signs
            ));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    @Override
    public List<String> getTopRankingSymbols(String type, int limit) {
        Set<String> set = switch (type) {
            case "losers" -> redisTemplate.opsForZSet().range(RANK_GAINERS, 0, limit - 1);
            case "volume" -> redisTemplate.opsForZSet().reverseRange(RANK_VOLUME, 0, limit - 1);
            default -> redisTemplate.opsForZSet().reverseRange(RANK_GAINERS, 0, limit - 1);
        };
        return set == null ? List.of() : new ArrayList<>(set);
    }
}
