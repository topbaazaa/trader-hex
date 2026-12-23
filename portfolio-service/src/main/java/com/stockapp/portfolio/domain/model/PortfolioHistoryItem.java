package com.stockapp.portfolio.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PortfolioHistoryItem(
        UUID id,
        UUID userId,
        String eventType,
        String symbol,
        String market,
        String currency,
        BigDecimal quantity,
        BigDecimal price,
        BigDecimal feeAmount,
        BigDecimal realizedPnL,
        String referenceId,
        String description,
        Instant occurredAt
) {}
