package com.stockapp.portfolio.adapter.out.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.portfolio.application.port.out.MarketPriceClientPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
public class MarketPriceRestClient implements MarketPriceClientPort {

    private static final BigDecimal FALLBACK_FX = new BigDecimal("34.0000");

    private final RestClient restClient;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public MarketPriceRestClient(@Value("${clients.market-data-url}") String marketDataUrl,
                                 StringRedisTemplate redisTemplate,
                                 ObjectMapper objectMapper) {
        this.restClient = RestClient.builder().baseUrl(marketDataUrl).build();
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<StockQuote> getQuote(String symbol) {
        // 1. Read canonical live snapshot from Redis market:stock:{symbol} first
        try {
            String raw = redisTemplate.opsForValue().get("market:stock:" + symbol);
            if (raw != null && !raw.isBlank()) {
                JsonNode n = objectMapper.readTree(raw);
                BigDecimal lastPrice = new BigDecimal(n.path("lastPrice").asText("0"));
                if (lastPrice.compareTo(BigDecimal.ZERO) > 0) {
                    List<String> signs = new ArrayList<>();
                    if (n.has("activeSigns") && n.get("activeSigns").isArray()) {
                        n.get("activeSigns").forEach(el -> signs.add(el.asText()));
                    }
                    String market = n.path("market").asText("US");
                    String currency = n.path("currency").asText("SET".equalsIgnoreCase(market) ? "THB" : "USD");
                    return Optional.of(new StockQuote(symbol, symbol, market, currency, lastPrice, signs));
                }
            }
        } catch (Exception ignored) {}

        // 2. Fallback to market-data-service REST API on Redis cache miss
        try {
            QuoteResponse res = restClient.get()
                    .uri("/api/market/stocks/{symbol}", symbol)
                    .retrieve()
                    .body(QuoteResponse.class);
            if (res == null || res.price() == null) {
                return Optional.empty();
            }
            return Optional.of(new StockQuote(
                    res.symbol(),
                    res.name() == null ? res.symbol() : res.name(),
                    res.market() == null ? "US" : res.market(),
                    res.currency() == null ? "USD" : res.currency(),
                    res.price(),
                    res.activeSigns() == null ? List.of() : res.activeSigns()
            ));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    @Override
    public BigDecimal getUsdThbRate() {
        try {
            String cached = redisTemplate.opsForValue().get("market:fx:USDTHB");
            if (cached != null && !cached.isBlank()) {
                BigDecimal val = new BigDecimal(cached.trim());
                if (val.compareTo(BigDecimal.ZERO) > 0) {
                    return val;
                }
            }
        } catch (Exception ignored) {}
        try {
            FxResponse fx = restClient.get()
                    .uri("/api/market/fx/USDTHB")
                    .retrieve()
                    .body(FxResponse.class);
            if (fx != null && fx.rate() != null && fx.rate().compareTo(BigDecimal.ZERO) > 0) {
                return fx.rate();
            }
        } catch (Exception ignored) {}
        return FALLBACK_FX;
    }

    private record QuoteResponse(String symbol, String name, String market, String currency,
                                 BigDecimal price, List<String> activeSigns) {}
    private record FxResponse(String pair, BigDecimal rate) {}
}
