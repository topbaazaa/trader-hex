package com.stockapp.market.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

public record PricePoint(Instant time, BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal close, long volume) {}
