package com.stockapp.order.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "orders", uniqueConstraints = {
        @UniqueConstraint(name = "uk_order_user_idempotency", columnNames = {"user_id", "idempotency_key"})
}, indexes = {
        @Index(name = "idx_orders_user_created", columnList = "user_id, created_at")
})
public class OrderJpaEntity {
    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;
    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;
    @Column(name = "symbol", length = 20, nullable = false)
    private String symbol;
    @Column(name = "market", columnDefinition = "ENUM('SET','US')", nullable = false)
    private String market;
    @Column(name = "currency", columnDefinition = "ENUM('THB','USD')", nullable = false)
    private String currency;
    @Column(name = "requested_amount", precision = 19, scale = 4)
    private BigDecimal requestedAmount;
    @Column(name = "side", length = 10, nullable = false)
    private String side;
    @Column(name = "order_type", length = 15, nullable = false)
    private String orderType;
    @Column(name = "account_type", length = 20, nullable = false)
    private String accountType;
    @Column(name = "quantity", precision = 19, scale = 8, nullable = false)
    private BigDecimal quantity;
    @Column(name = "filled_quantity", precision = 19, scale = 8, nullable = false)
    private BigDecimal filledQuantity;
    @Column(name = "limit_price", precision = 19, scale = 4)
    private BigDecimal limitPrice;
    @Column(name = "estimated_price", precision = 19, scale = 4, nullable = false)
    private BigDecimal estimatedPrice;
    @Column(name = "executed_price", precision = 19, scale = 4)
    private BigDecimal executedPrice;
    @Column(name = "fee_amount", precision = 19, scale = 4, nullable = false)
    private BigDecimal feeAmount;
    @Column(name = "total_amount", precision = 19, scale = 4, nullable = false)
    private BigDecimal totalAmount;
    @Column(name = "idempotency_key", length = 100, nullable = false)
    private String idempotencyKey;
    @Column(name = "applied_signs_json", columnDefinition = "json")
    private String appliedSignsJson;
    @Column(name = "status", length = 20, nullable = false)
    private String status;
    @Column(name = "reject_reason", length = 255)
    private String rejectReason;
    @Version
    @Column(name = "version", nullable = false)
    private long version;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public OrderJpaEntity() {}
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getMarket() { return market; }
    public void setMarket(String market) { this.market = market; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getRequestedAmount() { return requestedAmount; }
    public void setRequestedAmount(BigDecimal requestedAmount) { this.requestedAmount = requestedAmount; }
    public String getSide() { return side; }
    public void setSide(String side) { this.side = side; }
    public String getOrderType() { return orderType; }
    public void setOrderType(String orderType) { this.orderType = orderType; }
    public String getAccountType() { return accountType; }
    public void setAccountType(String accountType) { this.accountType = accountType; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getFilledQuantity() { return filledQuantity; }
    public void setFilledQuantity(BigDecimal filledQuantity) { this.filledQuantity = filledQuantity; }
    public BigDecimal getLimitPrice() { return limitPrice; }
    public void setLimitPrice(BigDecimal limitPrice) { this.limitPrice = limitPrice; }
    public BigDecimal getEstimatedPrice() { return estimatedPrice; }
    public void setEstimatedPrice(BigDecimal estimatedPrice) { this.estimatedPrice = estimatedPrice; }
    public BigDecimal getExecutedPrice() { return executedPrice; }
    public void setExecutedPrice(BigDecimal executedPrice) { this.executedPrice = executedPrice; }
    public BigDecimal getFeeAmount() { return feeAmount; }
    public void setFeeAmount(BigDecimal feeAmount) { this.feeAmount = feeAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getAppliedSignsJson() { return appliedSignsJson; }
    public void setAppliedSignsJson(String appliedSignsJson) { this.appliedSignsJson = appliedSignsJson; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
