package com.stockapp.market.application.service;

import com.stockapp.market.application.port.out.ExternalMarketDataPort;
import com.stockapp.market.application.port.out.MarketChartCachePort;
import com.stockapp.market.domain.exception.MarketDomainException;
import com.stockapp.market.domain.model.StockCandle;
import com.stockapp.market.domain.model.StockQuote;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GetMarketChartApplicationServiceTest {

    @Mock
    private ExternalMarketDataPort externalMarketDataPort;
    @Mock
    private MarketChartCachePort cachePort;

    @InjectMocks
    private GetMarketChartApplicationService service;

    @Test
    void returnsCachedQuoteWithoutCallingExternalApi() {
        StockQuote cached = StockQuote.of("DELTA.BK", new BigDecimal("178.00"), new BigDecimal("171.00"), "THB");
        when(cachePort.getQuote("DELTA.BK")).thenReturn(Optional.of(cached));

        StockQuote result = service.getQuote("delta.bk");

        assertEquals("DELTA.BK", result.symbol());
        assertEquals(new BigDecimal("7.0000"), result.change());
        verifyNoInteractions(externalMarketDataPort);
    }

    @Test
    void fetchesAndCachesCandlesOnCacheMiss() {
        List<StockCandle> candles = List.of(
                new StockCandle(1766000000L, new BigDecimal("175.0"), new BigDecimal("179.0"), new BigDecimal("174.5"), new BigDecimal("178.0"), 12000L)
        );
        when(cachePort.getCandles("DELTA.BK", "1d", "1mo")).thenReturn(Optional.empty());
        when(externalMarketDataPort.fetchCandles("DELTA.BK", "1d", "1mo")).thenReturn(candles);

        List<StockCandle> result = service.getCandles("delta.bk", "1D", "1MO");

        assertEquals(1, result.size());
        assertEquals(new BigDecimal("178.0000"), result.get(0).close());
        verify(cachePort).cacheCandles("DELTA.BK", "1d", "1mo", candles);
    }

    @Test
    void rejectsUnsupportedInterval() {
        assertThrows(MarketDomainException.class, () -> service.getCandles("AAPL", "99m", "1mo"));
        verifyNoInteractions(externalMarketDataPort);
    }
}
