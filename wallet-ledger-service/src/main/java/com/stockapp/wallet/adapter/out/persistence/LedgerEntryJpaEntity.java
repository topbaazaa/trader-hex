package com.stockapp.wallet.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Append-only immutable financial ledger table. Never update or delete rows.
 */
@Entity
@Table(name = "ledger_entries", indexes = {
        @Index(name = "idx_ledger_user_created", columnList = "user_id, created_at")
})
public class LedgerEntryJpaEntity {
    @Id
    @Column(name = "id", length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "user_id", length = 36, nullable = false, updatable = false)
    private String userId;

    @Column(name = "entry_type", length = 30, nullable = false, updatable = false)
    private String entryType;

    @Column(name = "currency", columnDefinition = "ENUM('THB','USD')", nullable = false, updatable = false)
    private String currency;

    @Column(name = "direction", length = 10, nullable = false, updatable = false)
    private String direction;

    @Column(name = "amount", precision = 19, scale = 4, nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(name = "balance_before", precision = 19, scale = 4, nullable = false, updatable = false)
    private BigDecimal balanceBefore;

    @Column(name = "balance_after", precision = 19, scale = 4, nullable = false, updatable = false)
    private BigDecimal balanceAfter;

    @Column(name = "fx_rate", precision = 19, scale = 4, updatable = false)
    private BigDecimal fxRate;

    @Column(name = "reference_id", length = 64, nullable = false, updatable = false)
    private String referenceId;

    @Column(name = "description", length = 255, nullable = false, updatable = false)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public LedgerEntryJpaEntity() {}
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getEntryType() { return entryType; }
    public void setEntryType(String entryType) { this.entryType = entryType; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getBalanceBefore() { return balanceBefore; }
    public void setBalanceBefore(BigDecimal balanceBefore) { this.balanceBefore = balanceBefore; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public void setBalanceAfter(BigDecimal balanceAfter) { this.balanceAfter = balanceAfter; }
    public BigDecimal getFxRate() { return fxRate; }
    public void setFxRate(BigDecimal fxRate) { this.fxRate = fxRate; }
    public String getReferenceId() { return referenceId; }
    public void setReferenceId(String referenceId) { this.referenceId = referenceId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
