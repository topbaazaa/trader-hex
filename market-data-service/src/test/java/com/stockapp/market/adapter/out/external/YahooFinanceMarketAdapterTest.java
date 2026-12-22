package com.stockapp.market.adapter.out.external;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.market.application.port.out.StockRepositoryPort;
import com.stockapp.market.domain.model.Stock;
import com.stockapp.market.domain.model.TradingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class YahooFinanceMarketAdapterTest {

    @Mock
    private StockRepositoryPort stockRepository;

    private YahooFinanceMarketAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new YahooFinanceMarketAdapter("https://query1.finance.yahoo.com", new ObjectMapper(), stockRepository);
    }

    @Test
    void mapsSetIndexToYahooSetIndexSymbol() {
        assertEquals("^SET.BK", adapter.resolveYahooSymbol("SET"));
        assertEquals("^SET.BK", adapter.resolveYahooSymbol("set"));
        assertEquals("^SET.BK", adapter.resolveYahooSymbol("^SET"));
    }

    @Test
    void appendsBkSuffixWhenStockMarketInDbIsSet() {
        Stock customThaiStock = new Stock(99L, "MTC", "Muangthai Capital", "Finance", "STOCK", "SET", "THB",
                new BigDecimal("45.00"), new BigDecimal("44.50"), 1000L, TradingStatus.ACTIVE,
                false, true, BigDecimal.ONE, 0L, Instant.now(), List.of());
        when(stockRepository.findBySymbol("MTC")).thenReturn(Optional.of(customThaiStock));

        assertEquals("MTC.BK", adapter.resolveYahooSymbol("MTC"));
    }

    @Test
    void keepsUsTickerAndAlreadySuffixedSymbolsUnchanged() {
        when(stockRepository.findBySymbol("AAPL")).thenReturn(Optional.empty());
        assertEquals("AAPL", adapter.resolveYahooSymbol("AAPL"));
        assertEquals("DELTA.BK", adapter.resolveYahooSymbol("DELTA.BK"));
        assertEquals("^GSPC", adapter.resolveYahooSymbol("^GSPC"));
    }
}
