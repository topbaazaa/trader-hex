package com.stockapp.market.application.service;

import com.stockapp.market.application.port.out.StockCachePort;
import com.stockapp.market.application.port.out.StockRepositoryPort;
import com.stockapp.market.application.port.out.StockSignRepositoryPort;
import com.stockapp.market.application.port.out.WatchlistRepositoryPort;
import com.stockapp.market.domain.model.SignCode;
import com.stockapp.market.domain.model.Stock;
import com.stockapp.market.domain.model.StockSign;
import com.stockapp.market.domain.model.TradingStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MarketDataApplicationServiceTest {

    @Mock
    private StockRepositoryPort stockRepository;
    @Mock
    private StockSignRepositoryPort signRepository;
    @Mock
    private StockCachePort stockCache;
    @Mock
    private WatchlistRepositoryPort watchlistRepository;

    @InjectMocks
    private MarketDataApplicationService service;

    @Test
    void postingT1SignEnablesCashBalanceOnlyAndSyncsRedis() {
        Stock stock = baseStock(1L, "KBANK", TradingStatus.ACTIVE, false);
        when(stockRepository.findBySymbol("KBANK")).thenReturn(Optional.of(stock));
        when(signRepository.save(any(StockSign.class))).thenAnswer(inv -> {
            StockSign s = inv.getArgument(0);
            return new StockSign(10L, s.getStockId(), s.getSignCode(), s.getReason(),
                    s.getEffectiveDate(), s.getExpiryDate(), s.isActive(), s.getCreatedBy(), s.getCreatedAt());
        });
        when(stockRepository.save(any(Stock.class))).thenAnswer(inv -> inv.getArgument(0));

        StockSign posted = service.addSign("KBANK", SignCode.T1, "Surveillance level 1",
                LocalDate.now(), LocalDate.now().plusDays(21), "admin");

        assertEquals(SignCode.T1, posted.getSignCode());
        assertTrue(stock.isCashBalanceOnly());
        verify(stockCache, times(1)).cacheStock(stock);
    }

    @Test
    void postingHaltSignChangesTradingStatusAndFreezesTicks() {
        Stock stock = baseStock(2L, "ADVANC", TradingStatus.ACTIVE, false);
        BigDecimal originalPrice = stock.getPrice();
        stock.applySignRulesOnPost(SignCode.H);

        assertEquals(TradingStatus.HALT, stock.getTradingStatus());

        stock.applyTick(new BigDecimal("999.0000"), 10000L, Instant.now());
        assertEquals(originalPrice, stock.getPrice());
    }

    @Test
    void removingLastCashBalanceSignClearsFlagAndSyncsRedis() {
        StockSign t1 = new StockSign(5L, 1L, SignCode.T1, "Level 1",
                LocalDate.now(), null, true, "admin", Instant.now());
        Stock stock = new Stock(1L, "KBANK", "Kasikornbank", "Banking", "STOCK", "SET", "THB",
                new BigDecimal("152.00"), new BigDecimal("150.00"), 1000L,
                TradingStatus.ACTIVE, true, false, new BigDecimal("10.0000"), 0L, Instant.now(), List.of(t1));

        when(stockRepository.findBySymbol("KBANK")).thenReturn(Optional.of(stock));
        when(signRepository.findById(5L)).thenReturn(Optional.of(t1));
        when(signRepository.findActiveByStockId(1L)).thenReturn(List.of());
        when(signRepository.save(any(StockSign.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stockRepository.save(any(Stock.class))).thenAnswer(inv -> inv.getArgument(0));

        Stock updated = service.removeSign("KBANK", 5L);

        assertFalse(t1.isActive());
        assertFalse(updated.isCashBalanceOnly());
        assertEquals(TradingStatus.ACTIVE, updated.getTradingStatus());
        verify(stockCache, times(1)).cacheStock(updated);
    }

    private Stock baseStock(Long id, String symbol, TradingStatus status, boolean cashOnly) {
        return new Stock(id, symbol, symbol + " Corp", "Tech", "STOCK", "SET", "THB",
                new BigDecimal("100.0000"), new BigDecimal("98.0000"), 50000L,
                status, cashOnly, true, new BigDecimal("1.0000"), 0L, Instant.now(), List.of());
    }
}
