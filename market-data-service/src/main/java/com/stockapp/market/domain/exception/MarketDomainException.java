package com.stockapp.market.domain.exception;

public class MarketDomainException extends RuntimeException {
    private final String code;

    public MarketDomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() { return code; }
}
