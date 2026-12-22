package com.stockapp.order.adapter.in.web;

import com.stockapp.order.application.port.in.OrderUseCase;
import com.stockapp.order.domain.model.AccountType;
import com.stockapp.order.domain.model.Order;
import com.stockapp.order.domain.model.OrderExecution;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Orders & Executions", description = "Place, inspect, and cancel buy/sell orders with pre-trade validation")
public class OrderController {

    private final OrderUseCase orderUseCase;

    public OrderController(OrderUseCase orderUseCase) {
        this.orderUseCase = orderUseCase;
    }

    @PostMapping
    @Operation(
            summary = "Place a BUY or SELL order",
            description = "Checks Redis Idempotency-Key, verifies Trading PIN, validates stock tradingStatus & cashBalanceOnly via Redis market:stock:{symbol}, and snapshots activeSigns."
    )
    @ApiResponse(responseCode = "202", description = "Order accepted as PENDING and queued to Kafka Saga")
    @ApiResponse(responseCode = "422", description = "Order persisted as REJECTED due to pre-trade rule violation (STOCK_HALTED or CASH_BALANCE_REQUIRED)")
    public ResponseEntity<OrderResponse> placeOrder(
            Authentication auth,
            @Parameter(hidden = true) @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader,
            @Parameter(
                    name = "Idempotency-Key",
                    in = ParameterIn.HEADER,
                    required = true,
                    description = "Unique client-generated key (e.g., UUID) preventing duplicate order submission for 24h",
                    example = "550e8400-e29b-41d4-a716-446655440000"
            )
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PlaceOrderRequest req) {
        String bearer = authHeader.startsWith("Bearer ") ? authHeader.substring(7).trim() : authHeader;
        Order order = orderUseCase.placeOrder(new OrderUseCase.PlaceOrderCommand(
                UUID.fromString(auth.getName()),
                bearer,
                idempotencyKey,
                req.symbol(),
                req.side(),
                req.orderType(),
                req.accountType(),
                req.quantity(),
                req.limitPrice(),
                req.tradingPin()
        ));
        HttpStatus status = order.getStatus() == Order.Status.REJECTED
                ? HttpStatus.UNPROCESSABLE_ENTITY
                : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(OrderResponse.from(order));
    }

    @GetMapping
    @Operation(summary = "List all orders belonging to the authenticated user")
    public List<OrderResponse> listMyOrders(Authentication auth) {
        return orderUseCase.listMyOrders(UUID.fromString(auth.getName())).stream()
                .map(OrderResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single order (enforces ownership check)")
    public OrderResponse getOrder(Authentication auth, @PathVariable UUID id) {
        return OrderResponse.from(orderUseCase.getOrder(UUID.fromString(auth.getName()), id));
    }

    @GetMapping("/{id}/executions")
    @Operation(summary = "List execution fills (fee & VAT breakdown) for an order")
    public List<OrderExecutionResponse> getExecutions(Authentication auth, @PathVariable UUID id) {
        return orderUseCase.getOrderExecutions(UUID.fromString(auth.getName()), id).stream()
                .map(OrderExecutionResponse::from).toList();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Cancel an OPEN or PENDING order (enforces ownership check)")
    public OrderResponse cancelOrder(Authentication auth, @PathVariable UUID id) {
        return OrderResponse.from(orderUseCase.cancelOrder(UUID.fromString(auth.getName()), id));
    }

    @Schema(description = "Request payload to place a stock order")
    public record PlaceOrderRequest(
            @NotBlank @Schema(description = "Stock ticker symbol", example = "AAPL") String symbol,
            @NotNull @Schema(description = "Order side", example = "BUY") Order.Side side,
            @NotNull @Schema(description = "Order type", example = "MARKET") Order.OrderType orderType,
            @Schema(description = "Trading account type (defaults to CASH_BALANCE for backward compatibility)", example = "CASH_BALANCE")
            AccountType accountType,
            @NotNull @DecimalMin("0.0001") @Schema(description = "Number of shares", example = "1") BigDecimal quantity,
            @Schema(description = "Limit price (required for LIMIT orders)", example = "220.00") BigDecimal limitPrice,
            @NotBlank @Schema(description = "6-digit Trading PIN", example = "123456") String tradingPin
    ) {}

    @Schema(description = "Order details including applied market signs snapshot")
    public record OrderResponse(
            String id,
            String symbol,
            String side,
            String orderType,
            String accountType,
            BigDecimal quantity,
            BigDecimal limitPrice,
            BigDecimal estimatedPrice,
            BigDecimal executedPrice,
            BigDecimal feeAmount,
            BigDecimal totalAmount,
            List<String> appliedSigns,
            String status,
            String rejectReason,
            long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        static OrderResponse from(Order o) {
            return new OrderResponse(
                    o.getId().toString(), o.getSymbol(), o.getSide().name(), o.getOrderType().name(),
                    o.getAccountType().name(), o.getQuantity(), o.getLimitPrice(),
                    o.getEstimatedPrice(), o.getExecutedPrice(), o.getFeeAmount(), o.getTotalAmount(),
                    o.getAppliedSigns(), o.getStatus().name(), o.getRejectReason(),
                    o.getVersion(), o.getCreatedAt(), o.getUpdatedAt()
            );
        }
    }

    @Schema(description = "Partial/full order execution fill record")
    public record OrderExecutionResponse(
            String id,
            String orderId,
            BigDecimal executedQty,
            BigDecimal executedPrice,
            BigDecimal feeAmount,
            BigDecimal vatAmount,
            Instant executedAt
    ) {
        static OrderExecutionResponse from(OrderExecution ex) {
            return new OrderExecutionResponse(
                    ex.id().toString(), ex.orderId().toString(),
                    ex.executedQty(), ex.executedPrice(),
                    ex.feeAmount(), ex.vatAmount(), ex.executedAt()
            );
        }
    }
}
