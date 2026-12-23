package com.stockapp.wallet.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LedgerEntry(
        UUID id,
        UUID userId,
        String entryType,
        String currency,
        String direction,
        BigDecimal amount,
        BigDecimal balanceBefore,
        BigDecimal balanceAfter,
        BigDecimal fxRate,
        String referenceId,
        String description,
        Instant createdAt
) {}
