package com.stockapp.portfolio.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

public class Holding {
    private final UUID userId;
    private final String symbol;
    private BigDecimal quantity;
    private BigDecimal lockedQuantity;
    private BigDecimal averageCost;
    private Instant updatedAt;

    public Holding(UUID userId, String symbol, BigDecimal quantity, BigDecimal lockedQuantity,
                   BigDecimal averageCost, Instant updatedAt) {
        this.userId = userId;
        this.symbol = symbol;
        this.quantity = scale(quantity);
        this.lockedQuantity = scale(lockedQuantity);
        this.averageCost = scale(averageCost);
        this.updatedAt = updatedAt;
    }

    public UUID getUserId() { return userId; }
    public String getSymbol() { return symbol; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getLockedQuantity() { return lockedQuantity; }
    public BigDecimal getAverageCost() { return averageCost; }
    public Instant getUpdatedAt() { return updatedAt; }

    public BigDecimal getTotalQuantity() {
        return scale(quantity.add(lockedQuantity));
    }

    public void addBoughtShares(BigDecimal boughtQty, BigDecimal unitPrice) {
        BigDecimal existingQty = getTotalQuantity();
        BigDecimal existingCost = existingQty.multiply(averageCost);
        BigDecimal addedCost = boughtQty.multiply(unitPrice);
        BigDecimal newTotalQty = existingQty.add(boughtQty);
        this.averageCost = newTotalQty.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
                : existingCost.add(addedCost).divide(newTotalQty, 4, RoundingMode.HALF_UP);
        this.quantity = scale(this.quantity.add(boughtQty));
        this.updatedAt = Instant.now();
    }

    public void lockShares(BigDecimal qty) {
        if (this.quantity.compareTo(qty) < 0) {
            throw new IllegalStateException("Insufficient shares available to sell " + symbol);
        }
        this.quantity = scale(this.quantity.subtract(qty));
        this.lockedQuantity = scale(this.lockedQuantity.add(qty));
        this.updatedAt = Instant.now();
    }

    public void settleSoldShares(BigDecimal qty) {
        BigDecimal toDeduct = qty.min(this.lockedQuantity);
        this.lockedQuantity = scale(this.lockedQuantity.subtract(toDeduct));
        if (getTotalQuantity().compareTo(BigDecimal.ZERO) == 0) {
            this.averageCost = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        this.updatedAt = Instant.now();
    }

    public void unlockShares(BigDecimal qty) {
        BigDecimal toRelease = qty.min(this.lockedQuantity);
        this.lockedQuantity = scale(this.lockedQuantity.subtract(toRelease));
        this.quantity = scale(this.quantity.add(toRelease));
        this.updatedAt = Instant.now();
    }

    private static BigDecimal scale(BigDecimal val) {
        return val.setScale(4, RoundingMode.HALF_UP);
    }
}
