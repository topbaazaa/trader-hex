package com.stockapp.portfolio.adapter.out.persistence;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "holdings")
@IdClass(HoldingJpaEntity.HoldingId.class)
public class HoldingJpaEntity {
    @Id
    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Id
    @Column(name = "symbol", length = 20, nullable = false)
    private String symbol;

    @Column(name = "market", columnDefinition = "ENUM('SET','US')", nullable = false)
    private String market;

    @Column(name = "currency", columnDefinition = "ENUM('THB','USD')", nullable = false)
    private String currency;

    @Column(name = "quantity", precision = 19, scale = 8, nullable = false)
    private BigDecimal quantity;

    @Column(name = "locked_quantity", precision = 19, scale = 8, nullable = false)
    private BigDecimal lockedQuantity;

    @Column(name = "average_cost", precision = 19, scale = 4, nullable = false)
    private BigDecimal averageCost;

    @Column(name = "realized_pnl", precision = 19, scale = 4, nullable = false)
    private BigDecimal realizedPnL;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public HoldingJpaEntity() {}
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getMarket() { return market; }
    public void setMarket(String market) { this.market = market; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getLockedQuantity() { return lockedQuantity; }
    public void setLockedQuantity(BigDecimal lockedQuantity) { this.lockedQuantity = lockedQuantity; }
    public BigDecimal getAverageCost() { return averageCost; }
    public void setAverageCost(BigDecimal averageCost) { this.averageCost = averageCost; }
    public BigDecimal getRealizedPnL() { return realizedPnL; }
    public void setRealizedPnL(BigDecimal realizedPnL) { this.realizedPnL = realizedPnL; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public static class HoldingId implements Serializable {
        private String userId;
        private String symbol;
        public HoldingId() {}
        public HoldingId(String userId, String symbol) {
            this.userId = userId;
            this.symbol = symbol;
        }
        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof HoldingId that)) return false;
            return Objects.equals(userId, that.userId) && Objects.equals(symbol, that.symbol);
        }
        @Override
        public int hashCode() { return Objects.hash(userId, symbol); }
    }
}
