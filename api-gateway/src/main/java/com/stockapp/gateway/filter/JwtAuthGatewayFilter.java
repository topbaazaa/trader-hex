package com.stockapp.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

@Component
public class JwtAuthGatewayFilter implements GlobalFilter, Ordered {

    private static final String BLACKLIST_PREFIX = "blacklist:jwt:";
    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/api/auth/register",
            "/api/auth/login",
            "/api/auth/refresh",
            "/actuator/health"
    );

    private final SecretKey signingKey;
    private final ReactiveStringRedisTemplate redisTemplate;

    public JwtAuthGatewayFilter(
            @Value("${security.jwt.secret}") String jwtSecret,
            ReactiveStringRedisTemplate redisTemplate) {
        this.signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest original = exchange.getRequest();
        String path = original.getPath().value();
        HttpMethod method = original.getMethod();

        // Always strip client-supplied identity headers to prevent spoofing
        ServerHttpRequest sanitized = original.mutate()
                .headers(headers -> {
                    headers.remove("X-User-Id");
                    headers.remove("X-User-Email");
                    headers.remove("X-User-Roles");
                })
                .build();
        ServerWebExchange cleanExchange = exchange.mutate().request(sanitized).build();

        if (HttpMethod.OPTIONS.equals(method)) {
            return chain.filter(cleanExchange);
        }

        if (path.startsWith("/api/internal/")) {
            return writeError(cleanExchange, HttpStatus.FORBIDDEN, "Access to internal endpoints is forbidden");
        }

        if (isPublic(path, method)) {
            return chain.filter(cleanExchange);
        }

        String authHeader = sanitized.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return writeError(cleanExchange, HttpStatus.UNAUTHORIZED, "Missing or invalid Authorization header");
        }

        String token = authHeader.substring(7).trim();
        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException ex) {
            return writeError(cleanExchange, HttpStatus.UNAUTHORIZED, "Invalid or expired JWT token");
        }

        String tokenType = claims.get("type", String.class);
        if (!"ACCESS".equals(tokenType)) {
            return writeError(cleanExchange, HttpStatus.UNAUTHORIZED, "Access token required");
        }

        String jti = claims.getId();
        Mono<Boolean> blacklistedMono = (jti == null || jti.isBlank())
                ? Mono.just(false)
                : redisTemplate.hasKey(BLACKLIST_PREFIX + jti).defaultIfEmpty(false);

        return blacklistedMono.flatMap(isBlacklisted -> {
            if (Boolean.TRUE.equals(isBlacklisted)) {
                return writeError(cleanExchange, HttpStatus.UNAUTHORIZED, "Token has been revoked");
            }
            @SuppressWarnings("unchecked")
            List<String> roles = claims.get("roles", List.class);
            String rolesHeader = roles == null ? "" : String.join(",", roles);

            ServerHttpRequest mutatedRequest = sanitized.mutate()
                    .header("X-User-Id", claims.getSubject())
                    .header("X-User-Email", String.valueOf(claims.get("email", String.class)))
                    .header("X-User-Roles", rolesHeader)
                    .build();

            return chain.filter(cleanExchange.mutate().request(mutatedRequest).build());
        });
    }

    private boolean isPublic(String path, HttpMethod method) {
        if (PUBLIC_PATHS.contains(path)) {
            return true;
        }
        if (path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs") || path.startsWith("/webjars/")) {
            return true;
        }
        return HttpMethod.GET.equals(method) &&
                (path.startsWith("/api/market/stocks") || path.startsWith("/api/market/rankings") || path.startsWith("/api/market/fx"));
    }

    private Mono<Void> writeError(ServerWebExchange exchange, HttpStatus status, String message) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"error\":\"" + status.getReasonPhrase() + "\",\"message\":\"" + message + "\"}";
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        return exchange.getResponse().writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(bytes)));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
