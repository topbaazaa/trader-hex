package com.stockapp.order.adapter.in.web;

import com.stockapp.order.domain.exception.OrderDomainException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(OrderDomainException.class)
    public ResponseEntity<Map<String, Object>> handleDomain(OrderDomainException ex) {
        HttpStatus status = switch (ex.getCode()) {
            case "FORBIDDEN" -> HttpStatus.FORBIDDEN;
            case "ORDER_NOT_FOUND", "STOCK_NOT_FOUND" -> HttpStatus.NOT_FOUND;
            case "DUPLICATE_ORDER", "CANNOT_CANCEL" -> HttpStatus.CONFLICT;
            case "INVALID_PIN" -> HttpStatus.UNAUTHORIZED;
            case "PIN_LOCKED" -> HttpStatus.TOO_MANY_REQUESTS;
            case "STOCK_HALTED" -> HttpStatus.UNPROCESSABLE_ENTITY;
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
