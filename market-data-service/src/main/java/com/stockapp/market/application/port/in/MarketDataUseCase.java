package com.stockapp.market.application.port.in;

import com.stockapp.market.domain.model.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface MarketDataUseCase {
    List<Stock> listStocks(String query);
    Stock getStock(String symbol);
    List<PricePoint> getHistory(String symbol, String timeframe);
    List<Stock> getRankings(String type, int limit);
    Stock updateStockState(String symbol, TradingStatus tradingStatus, Boolean cashBalanceOnly,
                           Boolean shortSellEligible, BigDecimal parValue);
    List<StockSign> getActiveSigns(String symbol);
    StockSign addSign(String symbol, SignCode signCode, String reason,
                      LocalDate effectiveDate, LocalDate expiryDate, String createdBy);
    Stock removeSign(String symbol, Long signId);
    List<Stock> getWatchlist(UUID userId);
    void addToWatchlist(UUID userId, String symbol);
    void removeFromWatchlist(UUID userId, String symbol);
}
