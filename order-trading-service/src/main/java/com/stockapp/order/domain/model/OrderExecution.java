package com.stockapp.order.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

public record OrderExecution(
        UUID id,
        UUID orderId,
        BigDecimal executedQty,
        BigDecimal executedPrice,
        BigDecimal feeAmount,
        BigDecimal vatAmount,
        Instant executedAt
) {
    public OrderExecution {
        executedQty = executedQty.setScale(4, RoundingMode.HALF_UP);
        executedPrice = executedPrice.setScale(4, RoundingMode.HALF_UP);
        feeAmount = feeAmount.setScale(4, RoundingMode.HALF_UP);
        vatAmount = vatAmount.setScale(4, RoundingMode.HALF_UP);
    }
}
