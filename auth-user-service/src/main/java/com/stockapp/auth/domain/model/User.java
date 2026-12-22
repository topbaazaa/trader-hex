package com.stockapp.auth.domain.model;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public class User {
    private final UUID id;
    private final String email;
    private final String fullName;
    private String passwordHash;
    private String tradingPinHash;
    private final Set<Role> roles;
    private final Instant createdAt;

    public User(UUID id, String email, String fullName, String passwordHash,
                String tradingPinHash, Set<Role> roles, Instant createdAt) {
        this.id = id;
        this.email = email;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.tradingPinHash = tradingPinHash;
        this.roles = Set.copyOf(roles);
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getFullName() { return fullName; }
    public String getPasswordHash() { return passwordHash; }
    public String getTradingPinHash() { return tradingPinHash; }
    public Set<Role> getRoles() { return roles; }
    public Instant getCreatedAt() { return createdAt; }

    public boolean hasTradingPin() {
        return tradingPinHash != null && !tradingPinHash.isBlank();
    }

    public void updateTradingPinHash(String tradingPinHash) {
        this.tradingPinHash = tradingPinHash;
    }
}
