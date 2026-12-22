package com.stockapp.auth.domain.exception;

public class AuthDomainException extends RuntimeException {
    private final String code;

    public AuthDomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() { return code; }
}
