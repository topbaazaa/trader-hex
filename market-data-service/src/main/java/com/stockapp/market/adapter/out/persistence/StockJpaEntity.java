package com.stockapp.market.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "stocks", uniqueConstraints = {
        @UniqueConstraint(name = "uk_stocks_symbol", columnNames = "symbol")
})
public class StockJpaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "symbol", length = 20, nullable = false, unique = true)
    private String symbol;

    @Column(name = "name", length = 120, nullable = false)
    private String name;

    @Column(name = "sector", length = 60, nullable = false)
    private String sector;

    @Column(name = "asset_type", length = 20, nullable = false)
    private String assetType;

    @Column(name = "market", length = 10, nullable = false)
    private String market;

    @Column(name = "currency", length = 10, nullable = false)
    private String currency;

    @Column(name = "price", precision = 19, scale = 4, nullable = false)
    private BigDecimal price;

    @Column(name = "previous_close", precision = 19, scale = 4, nullable = false)
    private BigDecimal previousClose;

    @Column(name = "volume", nullable = false)
    private long volume;

    @Column(name = "trading_status", length = 20, nullable = false)
    private String tradingStatus;

    @Column(name = "is_cash_balance_only", nullable = false)
    private boolean cashBalanceOnly;

    @Column(name = "is_short_sell_eligible", nullable = false)
    private boolean shortSellEligible;

    @Column(name = "par_value", precision = 19, scale = 4, nullable = false)
    private BigDecimal parValue;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public StockJpaEntity() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSector() { return sector; }
    public void setSector(String sector) { this.sector = sector; }
    public String getAssetType() { return assetType; }
    public void setAssetType(String assetType) { this.assetType = assetType; }
    public String getMarket() { return market; }
    public void setMarket(String market) { this.market = market; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public BigDecimal getPreviousClose() { return previousClose; }
    public void setPreviousClose(BigDecimal previousClose) { this.previousClose = previousClose; }
    public long getVolume() { return volume; }
    public void setVolume(long volume) { this.volume = volume; }
    public String getTradingStatus() { return tradingStatus; }
    public void setTradingStatus(String tradingStatus) { this.tradingStatus = tradingStatus; }
    public boolean isCashBalanceOnly() { return cashBalanceOnly; }
    public void setCashBalanceOnly(boolean cashBalanceOnly) { this.cashBalanceOnly = cashBalanceOnly; }
    public boolean isShortSellEligible() { return shortSellEligible; }
    public void setShortSellEligible(boolean shortSellEligible) { this.shortSellEligible = shortSellEligible; }
    public BigDecimal getParValue() { return parValue; }
    public void setParValue(BigDecimal parValue) { this.parValue = parValue; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
