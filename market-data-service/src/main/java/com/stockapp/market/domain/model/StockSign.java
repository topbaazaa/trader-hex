package com.stockapp.market.domain.model;

import java.time.Instant;
import java.time.LocalDate;

public class StockSign {
    private final Long id;
    private final Long stockId;
    private final SignCode signCode;
    private final String reason;
    private final LocalDate effectiveDate;
    private final LocalDate expiryDate;
    private boolean active;
    private final String createdBy;
    private final Instant createdAt;

    public StockSign(Long id, Long stockId, SignCode signCode, String reason,
                     LocalDate effectiveDate, LocalDate expiryDate, boolean active,
                     String createdBy, Instant createdAt) {
        this.id = id;
        this.stockId = stockId;
        this.signCode = signCode;
        this.reason = reason;
        this.effectiveDate = effectiveDate;
        this.expiryDate = expiryDate;
        this.active = active;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getStockId() { return stockId; }
    public SignCode getSignCode() { return signCode; }
    public String getReason() { return reason; }
    public LocalDate getEffectiveDate() { return effectiveDate; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public boolean isActive() { return active; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }

    public void deactivate() {
        this.active = false;
    }
}
