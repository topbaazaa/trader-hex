package com.stockapp.auth.application.port.in;

import com.stockapp.auth.domain.model.AuthTokens;
import com.stockapp.auth.domain.model.User;

import java.util.UUID;

public interface AuthUseCase {
    AuthTokens register(String email, String password, String fullName, String tradingPin);
    AuthTokens login(String email, String password);
    AuthTokens refresh(String refreshToken);
    void logout(String accessToken);
    User getCurrentUser(UUID userId);
}
