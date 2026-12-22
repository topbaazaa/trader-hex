package com.stockapp.auth.application.service;

import com.stockapp.auth.application.port.in.AuthUseCase;
import com.stockapp.auth.application.port.out.PasswordHasherPort;
import com.stockapp.auth.application.port.out.TokenBlacklistPort;
import com.stockapp.auth.application.port.out.TokenProviderPort;
import com.stockapp.auth.application.port.out.UserRepositoryPort;
import com.stockapp.auth.domain.exception.AuthDomainException;
import com.stockapp.auth.domain.model.AuthTokens;
import com.stockapp.auth.domain.model.Role;
import com.stockapp.auth.domain.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthApplicationService implements AuthUseCase {

    private final UserRepositoryPort userRepository;
    private final PasswordHasherPort passwordHasher;
    private final TokenProviderPort tokenProvider;
    private final TokenBlacklistPort tokenBlacklist;

    public AuthApplicationService(UserRepositoryPort userRepository,
                                  PasswordHasherPort passwordHasher,
                                  TokenProviderPort tokenProvider,
                                  TokenBlacklistPort tokenBlacklist) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.tokenProvider = tokenProvider;
        this.tokenBlacklist = tokenBlacklist;
    }

    @Override
    @Transactional
    public AuthTokens register(String email, String password, String fullName, String tradingPin) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new AuthDomainException("EMAIL_EXISTS", "Email is already registered");
        }
        String pinHash = (tradingPin != null && !tradingPin.isBlank())
                ? passwordHasher.hash(validatePinFormat(tradingPin))
                : null;

        User newUser = new User(
                UUID.randomUUID(),
                normalizedEmail,
                fullName.trim(),
                passwordHasher.hash(password),
                pinHash,
                Set.of(Role.ROLE_INVESTOR),
                Instant.now()
        );
        User saved = userRepository.save(newUser);
        return issueTokens(saved);
    }

    @Override
    public AuthTokens login(String email, String password) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new AuthDomainException("INVALID_CREDENTIALS", "Invalid email or password"));
        if (!passwordHasher.matches(password, user.getPasswordHash())) {
            throw new AuthDomainException("INVALID_CREDENTIALS", "Invalid email or password");
        }
        return issueTokens(user);
    }

    @Override
    public AuthTokens refresh(String refreshToken) {
        TokenProviderPort.ParsedToken parsed = tokenProvider.parseToken(refreshToken);
        if (!"REFRESH".equals(parsed.tokenType())) {
            throw new AuthDomainException("INVALID_TOKEN", "Refresh token required");
        }
        if (tokenBlacklist.isBlacklisted(parsed.jti())) {
            throw new AuthDomainException("TOKEN_REVOKED", "Refresh token has been revoked");
        }
        User user = userRepository.findById(parsed.userId())
                .orElseThrow(() -> new AuthDomainException("USER_NOT_FOUND", "User no longer exists"));

        // Rotate refresh token
        Duration remaining = Duration.between(Instant.now(), parsed.expiresAt());
        if (!remaining.isNegative() && !remaining.isZero()) {
            tokenBlacklist.blacklist(parsed.jti(), remaining);
        }
        return issueTokens(user);
    }

    @Override
    public void logout(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return;
        }
        TokenProviderPort.ParsedToken parsed = tokenProvider.parseToken(accessToken);
        Duration remaining = Duration.between(Instant.now(), parsed.expiresAt());
        if (!remaining.isNegative() && !remaining.isZero()) {
            tokenBlacklist.blacklist(parsed.jti(), remaining);
        }
    }

    @Override
    public User getCurrentUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new AuthDomainException("USER_NOT_FOUND", "User not found"));
    }

    private AuthTokens issueTokens(User user) {
        return new AuthTokens(
                tokenProvider.generateAccessToken(user),
                tokenProvider.generateRefreshToken(user),
                tokenProvider.getAccessTokenExpirySeconds(),
                user
        );
    }

    private String validatePinFormat(String pin) {
        if (!pin.matches("\\d{6}")) {
            throw new AuthDomainException("INVALID_PIN_FORMAT", "Trading PIN must be exactly 6 digits");
        }
        return pin;
    }
}
