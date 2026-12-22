package com.stockapp.auth.adapter.in.web;

import com.stockapp.auth.application.port.in.AuthUseCase;
import com.stockapp.auth.domain.model.AuthTokens;
import com.stockapp.auth.domain.model.User;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Register, login, refresh token, logout, and current profile")
public class AuthController {

    private final AuthUseCase authUseCase;

    public AuthController(AuthUseCase authUseCase) {
        this.authUseCase = authUseCase;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        AuthTokens tokens = authUseCase.register(req.email(), req.password(), req.fullName(), req.tradingPin());
        return AuthResponse.from(tokens);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        AuthTokens tokens = authUseCase.login(req.email(), req.password());
        return AuthResponse.from(tokens);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest req) {
        AuthTokens tokens = authUseCase.refresh(req.refreshToken());
        return AuthResponse.from(tokens);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            authUseCase.logout(authHeader.substring(7).trim());
        }
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        User user = authUseCase.getCurrentUser(UUID.fromString(authentication.getName()));
        return UserResponse.from(user);
    }

    public record RegisterRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotBlank @Size(min = 2, max = 120) String fullName,
            String tradingPin
    ) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    public record RefreshRequest(@NotBlank String refreshToken) {}

    public record UserResponse(String id, String email, String fullName, Set<String> roles, boolean hasTradingPin) {
        static UserResponse from(User u) {
            return new UserResponse(
                    u.getId().toString(),
                    u.getEmail(),
                    u.getFullName(),
                    u.getRoles().stream().map(Enum::name).collect(Collectors.toSet()),
                    u.hasTradingPin()
            );
        }
    }

    public record AuthResponse(String accessToken, String refreshToken, long expiresInSeconds, UserResponse user) {
        static AuthResponse from(AuthTokens t) {
            return new AuthResponse(t.accessToken(), t.refreshToken(), t.expiresInSeconds(), UserResponse.from(t.user()));
        }
    }
}
