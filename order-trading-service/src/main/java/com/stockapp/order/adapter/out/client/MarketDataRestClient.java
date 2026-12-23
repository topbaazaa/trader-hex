package com.stockapp.order.adapter.out.client;

import com.stockapp.order.application.port.out.MarketDataClientPort;
import com.stockapp.order.domain.exception.OrderDomainException;
import com.stockapp.order.domain.model.StockSnapshot;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.util.List;

@Component
public class MarketDataRestClient implements MarketDataClientPort {

    private final RestClient restClient;

    public MarketDataRestClient(@Value("${clients.market-data-url}") String url) {
        this.restClient = RestClient.builder().baseUrl(url).build();
    }

    @Override
    public StockSnapshot getStockSnapshot(String symbol) {
        try {
            QuoteResponse res = restClient.get()
                    .uri("/api/market/stocks/{symbol}", symbol)
                    .retrieve()
                    .body(QuoteResponse.class);
            if (res == null || res.price() == null) {
                throw new OrderDomainException("STOCK_NOT_FOUND", "Stock not found: " + symbol);
            }
            String tradingStatus = res.tradingStatus() != null ? res.tradingStatus() : res.status();
            return new StockSnapshot(
                    res.symbol(),
                    res.market(),
                    res.currency(),
                    res.price(),
                    tradingStatus == null ? "ACTIVE" : tradingStatus,
                    Boolean.TRUE.equals(res.cashBalanceOnly()),
                    res.activeSigns() == null ? List.of() : res.activeSigns()
            );
        } catch (RestClientResponseException ex) {
            throw new OrderDomainException("STOCK_NOT_FOUND", "Stock not found: " + symbol);
        }
    }

    private record QuoteResponse(
            String symbol,
            String market,
            String currency,
            BigDecimal price,
            String status,
            String tradingStatus,
            Boolean cashBalanceOnly,
            List<String> activeSigns
    ) {}
}
