package com.stockapp.auth.domain.model;

public record AuthTokens(String accessToken, String refreshToken, long expiresInSeconds, User user) {}
