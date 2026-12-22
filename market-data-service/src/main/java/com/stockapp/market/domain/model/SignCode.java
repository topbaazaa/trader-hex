package com.stockapp.market.domain.model;

public enum SignCode {
    H, SP, P,
    XD, XR, XW, XM, XA,
    C, CB, CS, CC, CF,
    T1, T2, T3,
    NP, NR, NC;

    public boolean requiresCashBalance() {
        return this == T1 || this == T2 || this == T3;
    }

    public boolean haltsTrading() {
        return this == H || this == SP || this == P;
    }

    public TradingStatus impliedTradingStatus() {
        return switch (this) {
            case H -> TradingStatus.HALT;
            case SP -> TradingStatus.SUSPENDED;
            case P -> TradingStatus.PAUSED;
            default -> TradingStatus.ACTIVE;
        };
    }
}
