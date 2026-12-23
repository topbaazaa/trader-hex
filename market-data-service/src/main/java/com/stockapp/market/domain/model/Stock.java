package com.stockapp.market.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure Java domain aggregate representing a tradable security and its active market signs.
 */
public class Stock {
    private final Long id;
    private final String symbol;
    private final String name;
    private final String sector;
    private final String assetType;
    private final String market;
    private final String currency;
    private BigDecimal price;
    private BigDecimal previousClose;
    private long volume;
    private TradingStatus tradingStatus;
    private boolean cashBalanceOnly;
    private boolean shortSellEligible;
    private BigDecimal parValue;
    private long version;
    private Instant updatedAt;
    private final List<StockSign> activeSigns;

    public Stock(Long id, String symbol, String name, String sector, String assetType, String market,
                 String currency, BigDecimal price, BigDecimal previousClose, long volume,
                 TradingStatus tradingStatus, boolean cashBalanceOnly, boolean shortSellEligible,
                 BigDecimal parValue, long version, Instant updatedAt, List<StockSign> activeSigns) {
        this.id = id;
        this.symbol = symbol;
        this.name = name;
        this.sector = sector;
        this.assetType = assetType;
        this.market = (market == null || market.isBlank()) ? "US" : market;
        this.currency = currency;
        this.price = price.setScale(4, RoundingMode.HALF_UP);
        this.previousClose = previousClose.setScale(4, RoundingMode.HALF_UP);
        this.volume = volume;
        this.tradingStatus = tradingStatus;
        this.cashBalanceOnly = cashBalanceOnly;
        this.shortSellEligible = shortSellEligible;
        this.parValue = (parValue == null ? BigDecimal.ONE : parValue).setScale(4, RoundingMode.HALF_UP);
        this.version = version;
        this.updatedAt = updatedAt;
        this.activeSigns = new ArrayList<>(activeSigns == null ? List.of() : activeSigns);
    }

    public Long getId() { return id; }
    public String getSymbol() { return symbol; }
    public String getName() { return name; }
    public String getSector() { return sector; }
    public String getAssetType() { return assetType; }
    public String getMarket() { return market; }
    public String getCurrency() { return currency; }
    public BigDecimal getPrice() { return price; }
    public BigDecimal getPreviousClose() { return previousClose; }
    public long getVolume() { return volume; }
    public TradingStatus getTradingStatus() { return tradingStatus; }
    public boolean isCashBalanceOnly() { return cashBalanceOnly; }
    public boolean isShortSellEligible() { return shortSellEligible; }
    public BigDecimal getParValue() { return parValue; }
    public long getVersion() { return version; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<StockSign> getActiveSigns() { return Collections.unmodifiableList(activeSigns); }

    public boolean isThaiMarket() {
        return "SET".equalsIgnoreCase(this.market);
    }

    public List<String> getActiveSignCodes() {
        return activeSigns.stream()
                .filter(StockSign::isActive)
                .map(s -> s.getSignCode().name())
                .distinct()
                .toList();
    }

    /**
     * Legacy compatibility status string for Phase 1 UI clients.
     */
    public String getLegacyStatus() {
        if (tradingStatus != TradingStatus.ACTIVE) {
            return tradingStatus == TradingStatus.SUSPENDED || tradingStatus == TradingStatus.PAUSED
                    ? "HALT" : tradingStatus.name();
        }
        if (cashBalanceOnly) {
            return "CASH_BALANCE";
        }
        if (getActiveSignCodes().contains("XD")) {
            return "XD";
        }
        return "ACTIVE";
    }

    public BigDecimal getChangeAmount() {
        return price.subtract(previousClose).setScale(4, RoundingMode.HALF_UP);
    }

    public BigDecimal getChangePercent() {
        if (previousClose.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return getChangeAmount()
                .multiply(BigDecimal.valueOf(100))
                .divide(previousClose, 4, RoundingMode.HALF_UP);
    }

    public void applyTick(BigDecimal newPrice, long addedVolume, Instant timestamp) {
        if (this.tradingStatus != TradingStatus.ACTIVE) {
            return;
        }
        this.price = newPrice.max(new BigDecimal("0.0100")).setScale(4, RoundingMode.HALF_UP);
        this.volume += Math.max(0L, addedVolume);
        this.updatedAt = timestamp;
    }

    /**
     * Synchronizes price and previousClose with an authoritative external quote feed
     * without altering tradingStatus or sign postings.
     */
    public void syncExternalQuote(BigDecimal lastPrice, BigDecimal prevClose, Instant timestamp) {
        if (lastPrice != null && lastPrice.compareTo(BigDecimal.ZERO) > 0) {
            this.price = lastPrice.setScale(4, RoundingMode.HALF_UP);
        }
        if (prevClose != null && prevClose.compareTo(BigDecimal.ZERO) > 0) {
            this.previousClose = prevClose.setScale(4, RoundingMode.HALF_UP);
        }
        this.updatedAt = timestamp;
    }

    public void updateTradingState(TradingStatus newStatus, Boolean cashBalanceOnly,
                                   Boolean shortSellEligible, BigDecimal parValue) {
        if (newStatus != null) {
            this.tradingStatus = newStatus;
        }
        if (cashBalanceOnly != null) {
            this.cashBalanceOnly = cashBalanceOnly;
        }
        if (shortSellEligible != null) {
            this.shortSellEligible = shortSellEligible;
        }
        if (parValue != null && parValue.compareTo(BigDecimal.ZERO) > 0) {
            this.parValue = parValue.setScale(4, RoundingMode.HALF_UP);
        }
        this.updatedAt = Instant.now();
    }

    public void applySignRulesOnPost(SignCode signCode) {
        if (signCode.requiresCashBalance()) {
            this.cashBalanceOnly = true;
        }
        if (signCode.haltsTrading()) {
            this.tradingStatus = signCode.impliedTradingStatus();
        }
        this.updatedAt = Instant.now();
    }

    public void recalculateFlagsFromActiveSigns(List<StockSign> remainingActiveSigns) {
        this.activeSigns.clear();
        this.activeSigns.addAll(remainingActiveSigns);

        boolean anyCashBalance = remainingActiveSigns.stream().anyMatch(s -> s.getSignCode().requiresCashBalance());
        this.cashBalanceOnly = anyCashBalance;

        if (this.tradingStatus != TradingStatus.DELISTED) {
            this.tradingStatus = remainingActiveSigns.stream()
                    .filter(s -> s.getSignCode().haltsTrading())
                    .map(s -> s.getSignCode().impliedTradingStatus())
                    .findFirst()
                    .orElse(TradingStatus.ACTIVE);
        }
        this.updatedAt = Instant.now();
    }
}
