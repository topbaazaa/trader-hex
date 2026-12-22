package com.stockapp.order.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class Order {
    private final UUID id;
    private final UUID userId;
    private final String symbol;
    private final Side side;
    private final OrderType orderType;
    private final AccountType accountType;
    private final BigDecimal quantity;
    private final BigDecimal limitPrice;
    private final BigDecimal estimatedPrice;
    private BigDecimal executedPrice;
    private final BigDecimal feeAmount;
    private final BigDecimal totalAmount;
    private final String idempotencyKey;
    private final List<String> appliedSigns;
    private Status status;
    private String rejectReason;
    private long version;
    private final Instant createdAt;
    private Instant updatedAt;

    public enum Side { BUY, SELL }
    public enum OrderType { MARKET, LIMIT }
    public enum Status { PENDING, OPEN, MATCHED, REJECTED, CANCELLED }

    public Order(UUID id, UUID userId, String symbol, Side side, OrderType orderType,
                 AccountType accountType, BigDecimal quantity, BigDecimal limitPrice,
                 BigDecimal estimatedPrice, BigDecimal executedPrice, BigDecimal feeAmount,
                 BigDecimal totalAmount, String idempotencyKey, List<String> appliedSigns,
                 Status status, String rejectReason, long version,
                 Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.userId = userId;
        this.symbol = symbol;
        this.side = side;
        this.orderType = orderType;
        this.accountType = accountType == null ? AccountType.CASH_BALANCE : accountType;
        this.quantity = scale(quantity);
        this.limitPrice = limitPrice == null ? null : scale(limitPrice);
        this.estimatedPrice = scale(estimatedPrice);
        this.executedPrice = executedPrice == null ? null : scale(executedPrice);
        this.feeAmount = scale(feeAmount);
        this.totalAmount = scale(totalAmount);
        this.idempotencyKey = idempotencyKey;
        this.appliedSigns = appliedSigns == null ? List.of() : List.copyOf(appliedSigns);
        this.status = status;
        this.rejectReason = rejectReason;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getSymbol() { return symbol; }
    public Side getSide() { return side; }
    public OrderType getOrderType() { return orderType; }
    public AccountType getAccountType() { return accountType; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getLimitPrice() { return limitPrice; }
    public BigDecimal getEstimatedPrice() { return estimatedPrice; }
    public BigDecimal getExecutedPrice() { return executedPrice; }
    public BigDecimal getFeeAmount() { return feeAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public List<String> getAppliedSigns() { return appliedSigns; }
    public Status getStatus() { return status; }
    public String getRejectReason() { return rejectReason; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void markMatched(BigDecimal matchPrice) {
        this.executedPrice = scale(matchPrice);
        this.status = Status.MATCHED;
        this.updatedAt = Instant.now();
    }

    public void markOpen() {
        this.status = Status.OPEN;
        this.updatedAt = Instant.now();
    }

    public void markRejected(String reason) {
        this.status = Status.REJECTED;
        this.rejectReason = reason;
        this.updatedAt = Instant.now();
    }

    public void markCancelled() {
        this.status = Status.CANCELLED;
        this.updatedAt = Instant.now();
    }

    private static BigDecimal scale(BigDecimal val) {
        return val.setScale(4, RoundingMode.HALF_UP);
    }
}
