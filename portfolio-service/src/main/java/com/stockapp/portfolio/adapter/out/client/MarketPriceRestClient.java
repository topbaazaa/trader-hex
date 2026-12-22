package com.stockapp.portfolio.adapter.out.client;

import com.stockapp.portfolio.application.port.out.MarketPriceClientPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.Optional;

@Component
public class MarketPriceRestClient implements MarketPriceClientPort {

    private final RestClient restClient;

    public MarketPriceRestClient(@Value("${clients.market-data-url}") String marketDataUrl) {
        this.restClient = RestClient.builder().baseUrl(marketDataUrl).build();
    }

    @Override
    public Optional<StockQuote> getQuote(String symbol) {
        try {
            QuoteResponse res = restClient.get()
                    .uri("/api/market/stocks/{symbol}", symbol)
                    .retrieve()
                    .body(QuoteResponse.class);
            if (res == null || res.price() == null) {
                return Optional.empty();
            }
            return Optional.of(new StockQuote(res.symbol(), res.name(), res.price()));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private record QuoteResponse(String symbol, String name, BigDecimal price) {}
}
