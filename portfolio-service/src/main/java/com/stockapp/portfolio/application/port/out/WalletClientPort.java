package com.stockapp.portfolio.application.port.out;

import java.math.BigDecimal;

public interface WalletClientPort {
    WalletBalances getBalances(String bearerToken);

    record WalletBalances(BigDecimal thbAvailable, BigDecimal thbLocked,
                          BigDecimal usdAvailable, BigDecimal usdLocked) {
        public BigDecimal thbTotal() { return thbAvailable.add(thbLocked); }
        public BigDecimal usdTotal() { return usdAvailable.add(usdLocked); }
    }
}
