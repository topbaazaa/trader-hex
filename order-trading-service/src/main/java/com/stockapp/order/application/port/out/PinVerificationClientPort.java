package com.stockapp.order.application.port.out;

public interface PinVerificationClientPort {
    void verifyPin(String bearerToken, String pin);
}
