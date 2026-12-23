package com.stockapp.wallet.application.port.out;

import java.math.BigDecimal;

public interface FxRatePort {
    BigDecimal getUsdThbRate();
}
