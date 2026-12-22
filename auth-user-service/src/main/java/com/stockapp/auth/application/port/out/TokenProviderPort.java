package com.stockapp.auth.application.port.out;

import com.stockapp.auth.domain.model.User;

import java.time.Instant;
import java.util.UUID;

public interface TokenProviderPort {
    String generateAccessToken(User user);
    String generateRefreshToken(User user);
    long getAccessTokenExpirySeconds();
    ParsedToken parseToken(String token);

    record ParsedToken(UUID userId, String jti, String tokenType, Instant expiresAt) {}
}
