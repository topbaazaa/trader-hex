package com.stockapp.order.adapter.out.cache;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.order.application.port.out.StockSnapshotCachePort;
import com.stockapp.order.domain.model.StockSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
public class RedisStockSnapshotAdapter implements StockSnapshotCachePort {

    private static final Logger log = LoggerFactory.getLogger(RedisStockSnapshotAdapter.class);
    private static final String KEY_PREFIX = "market:stock:";
    private static final String QUOTE_PREFIX = "market:quote:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisStockSnapshotAdapter(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<StockSnapshot> getSnapshot(String symbol) {
        String raw = redisTemplate.opsForValue().get(KEY_PREFIX + symbol);
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode node = objectMapper.readTree(raw);
            List<String> signs = new ArrayList<>();
            if (node.has("activeSigns") && node.get("activeSigns").isArray()) {
                node.get("activeSigns").forEach(el -> signs.add(el.asText()));
            }
            return Optional.of(new StockSnapshot(
                    node.path("symbol").asText(symbol),
                    node.path("market").asText("US"),
                    node.path("currency").asText("USD"),
                    new BigDecimal(node.path("lastPrice").asText()),
                    node.path("tradingStatus").asText("ACTIVE"),
                    node.path("cashBalanceOnly").asBoolean(false),
                    signs
            ));
        } catch (Exception ex) {
            log.warn("Failed parsing Redis snapshot for market:stock:{}", symbol, ex);
            return Optional.empty();
        }
    }

    @Override
    public Optional<BigDecimal> getLiveQuotePrice(String symbol) {
        String quoteRaw = redisTemplate.opsForValue().get(QUOTE_PREFIX + symbol);
        if (quoteRaw != null && !quoteRaw.isBlank()) {
            try {
                JsonNode node = objectMapper.readTree(quoteRaw);
                if (node.hasNonNull("lastPrice")) {
                    BigDecimal price = new BigDecimal(node.get("lastPrice").asText());
                    if (price.compareTo(BigDecimal.ZERO) > 0) {
                        return Optional.of(price);
                    }
                }
            } catch (Exception ex) {
                log.warn("Failed parsing Redis quote for market:quote:{}", symbol, ex);
            }
        }
        return getSnapshot(symbol)
                .map(StockSnapshot::lastPrice)
                .filter(p -> p.compareTo(BigDecimal.ZERO) > 0);
    }
}
