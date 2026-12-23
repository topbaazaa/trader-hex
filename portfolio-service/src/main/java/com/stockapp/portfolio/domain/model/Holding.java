package com.stockapp.portfolio.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

public class Holding {
    private final UUID userId;
    private final String symbol;
    private final String market;
    private final String currency;
    private BigDecimal quantity;
    private BigDecimal lockedQuantity;
    private BigDecimal averageCost;
    private BigDecimal realizedPnL;
    private Instant updatedAt;

    public Holding(UUID userId, String symbol, String market, String currency,
                   BigDecimal quantity, BigDecimal lockedQuantity,
                   BigDecimal averageCost, BigDecimal realizedPnL, Instant updatedAt) {
        this.userId = userId;
        this.symbol = symbol;
        this.market = (market == null || market.isBlank()) ? "US" : market;
        this.currency = (currency == null || currency.isBlank()) ? ("SET".equals(this.market) ? "THB" : "USD") : currency;
        this.quantity = scaleQty(quantity);
        this.lockedQuantity = scaleQty(lockedQuantity);
        this.averageCost = scaleMoney(averageCost);
        this.realizedPnL = realizedPnL == null ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP) : scaleMoney(realizedPnL);
        this.updatedAt = updatedAt;
    }

    public UUID getUserId() { return userId; }
    public String getSymbol() { return symbol; }
    public String getMarket() { return market; }
    public String getCurrency() { return currency; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getLockedQuantity() { return lockedQuantity; }
    public BigDecimal getAverageCost() { return averageCost; }
    public BigDecimal getRealizedPnL() { return realizedPnL; }
    public Instant getUpdatedAt() { return updatedAt; }

    public BigDecimal getTotalQuantity() {
        return scaleQty(quantity.add(lockedQuantity));
    }

    public void addBoughtShares(BigDecimal boughtQty, BigDecimal unitPrice) {
        BigDecimal existingQty = getTotalQuantity();
        BigDecimal existingCost = existingQty.multiply(averageCost);
        BigDecimal addedCost = boughtQty.multiply(unitPrice);
        BigDecimal newTotalQty = existingQty.add(boughtQty);
        this.averageCost = newTotalQty.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
                : existingCost.add(addedCost).divide(newTotalQty, 4, RoundingMode.HALF_UP);
        this.quantity = scaleQty(this.quantity.add(boughtQty));
        this.updatedAt = Instant.now();
    }

    public void lockShares(BigDecimal qty) {
        if (this.quantity.compareTo(qty) < 0) {
            throw new IllegalStateException("Insufficient shares available to sell " + symbol);
        }
        this.quantity = scaleQty(this.quantity.subtract(qty));
        this.lockedQuantity = scaleQty(this.lockedQuantity.add(qty));
        this.updatedAt = Instant.now();
    }

    public void settleSoldShares(BigDecimal qty, BigDecimal executedPrice) {
        BigDecimal toDeduct = qty.min(this.lockedQuantity);
        if (executedPrice != null) {
            BigDecimal gain = executedPrice.subtract(this.averageCost).multiply(toDeduct);
            this.realizedPnL = scaleMoney(this.realizedPnL.add(gain));
        }
        this.lockedQuantity = scaleQty(this.lockedQuantity.subtract(toDeduct));
        if (getTotalQuantity().compareTo(BigDecimal.ZERO) == 0) {
            this.averageCost = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        this.updatedAt = Instant.now();
    }

    public void unlockShares(BigDecimal qty) {
        BigDecimal toRelease = qty.min(this.lockedQuantity);
        this.lockedQuantity = scaleQty(this.lockedQuantity.subtract(toRelease));
        this.quantity = scaleQty(this.quantity.add(toRelease));
        this.updatedAt = Instant.now();
    }

    private static BigDecimal scaleMoney(BigDecimal val) {
        return val.setScale(4, RoundingMode.HALF_UP);
    }

    private static BigDecimal scaleQty(BigDecimal val) {
        return val.setScale(8, RoundingMode.DOWN);
    }
}
