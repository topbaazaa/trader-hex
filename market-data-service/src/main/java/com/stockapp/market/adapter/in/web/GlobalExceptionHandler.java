package com.stockapp.market.adapter.in.web;

import com.stockapp.market.domain.exception.MarketDomainException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(MarketDomainException.class)
    public ResponseEntity<Map<String, Object>> handleDomain(MarketDomainException ex) {
        HttpStatus status = switch (ex.getCode()) {
            case "STOCK_NOT_FOUND", "SIGN_NOT_FOUND", "EXTERNAL_SYMBOL_NOT_FOUND" -> HttpStatus.NOT_FOUND;
            case "EXTERNAL_RATE_LIMITED" -> HttpStatus.TOO_MANY_REQUESTS;
            case "EXTERNAL_MARKET_ERROR" -> HttpStatus.BAD_GATEWAY;
            default -> HttpStatus.BAD_REQUEST;
        };
        return ResponseEntity.status(status).body(Map.of(
                "code", ex.getCode(),
                "message", ex.getMessage(),
                "timestamp", Instant.now().toString()
        ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .findFirst().orElse("Validation error");
        return ResponseEntity.badRequest().body(Map.of(
                "code", "VALIDATION_ERROR",
                "message", msg,
                "timestamp", Instant.now().toString()
        ));
    }
}
