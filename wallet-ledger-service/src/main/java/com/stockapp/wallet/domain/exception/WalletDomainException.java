package com.stockapp.wallet.domain.exception;

public class WalletDomainException extends RuntimeException {
    private final String code;

    public WalletDomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() { return code; }
}
