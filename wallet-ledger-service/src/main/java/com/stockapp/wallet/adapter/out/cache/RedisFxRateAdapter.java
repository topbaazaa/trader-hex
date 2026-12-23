package com.stockapp.wallet.adapter.out.cache;

import com.stockapp.wallet.application.port.out.FxRatePort;
import com.stockapp.wallet.domain.exception.WalletDomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

/**
 * Reads live USD/THB rate strictly server-side from Redis key market:fx:USDTHB,
 * falling back to market-data-service if Redis cache is cold.
 */
@Component
public class RedisFxRateAdapter implements FxRatePort {

    private static final Logger log = LoggerFactory.getLogger(RedisFxRateAdapter.class);
    private static final String FX_KEY = "market:fx:USDTHB";

    private final StringRedisTemplate redisTemplate;
    private final RestClient restClient;

    public RedisFxRateAdapter(StringRedisTemplate redisTemplate,
                              @Value("${clients.market-data-url}") String marketDataUrl) {
        this.redisTemplate = redisTemplate;
        this.restClient = RestClient.builder().baseUrl(marketDataUrl).build();
    }

    @Override
    public BigDecimal getUsdThbRate() {
        String cached = redisTemplate.opsForValue().get(FX_KEY);
        if (cached != null && !cached.isBlank()) {
            try {
                BigDecimal parsed = new BigDecimal(cached.trim());
                if (parsed.compareTo(BigDecimal.ZERO) > 0) {
                    return parsed;
                }
            } catch (NumberFormatException ex) {
                log.warn("Invalid FX rate value in Redis {}: {}", FX_KEY, cached);
            }
        }
        try {
            FxResponse res = restClient.get()
                    .uri("/api/market/fx/USDTHB")
                    .retrieve()
                    .body(FxResponse.class);
            if (res != null && res.rate() != null && res.rate().compareTo(BigDecimal.ZERO) > 0) {
                return res.rate();
            }
        } catch (Exception ex) {
            log.warn("Fallback FX lookup to market-data-service failed", ex);
        }
        throw new WalletDomainException("FX_RATE_UNAVAILABLE", "Live USD/THB exchange rate is unavailable");
    }

    private record FxResponse(String pair, BigDecimal rate) {}
}
