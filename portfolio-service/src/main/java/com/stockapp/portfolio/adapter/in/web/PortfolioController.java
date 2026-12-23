package com.stockapp.portfolio.adapter.in.web;

import com.stockapp.portfolio.application.port.in.PortfolioUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/portfolio")
@Tag(name = "Portfolio", description = "Multi-currency holdings, net worth summary, allocation, and trade history")
public class PortfolioController {

    private final PortfolioUseCase portfolioUseCase;

    public PortfolioController(PortfolioUseCase portfolioUseCase) {
        this.portfolioUseCase = portfolioUseCase;
    }

    @GetMapping
    @Operation(summary = "Legacy portfolio endpoint (holdings + THB/USD buckets)")
    public PortfolioUseCase.PortfolioSummary getMyPortfolio(Authentication auth) {
        return portfolioUseCase.getPortfolio(extractUserId(auth));
    }

    @GetMapping("/summary")
    @Operation(summary = "Get full portfolio dashboard summary with THB/USD wallets and asset allocation")
    public PortfolioUseCase.PortfolioDashboardSummary getSummary(
            Authentication auth,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader) {
        return portfolioUseCase.getSummary(extractUserId(auth), authHeader);
    }

    @GetMapping("/holdings")
    @Operation(summary = "Get live-priced holdings filtered by market (ALL, SET, US)")
    public List<HoldingItemResponse> getHoldings(
            Authentication auth,
            @Parameter(description = "Market filter: ALL, SET, or US", example = "ALL")
            @RequestParam(defaultValue = "ALL") String market) {
        return portfolioUseCase.getHoldings(extractUserId(auth), market).stream()
                .map(h -> new HoldingItemResponse(
                        h.symbol(), h.name(), h.market(), h.currency(),
                        h.quantity(), h.lockedQuantity(), h.totalQuantity(),
                        h.averageCost(), h.currentPrice(), h.marketValue(),
                        h.costBasis(), h.unrealizedPnL(), h.unrealizedPnLPercent(),
                        h.realizedPnL(), h.activeSigns()
                ))
                .toList();
    }

    @GetMapping("/history")
    @Operation(summary = "Get trade execution, dividend, and split history for the authenticated user")
    public List<PortfolioHistoryResponse> getHistory(Authentication auth) {
        return portfolioUseCase.getHistory(extractUserId(auth)).stream()
                .map(item -> new PortfolioHistoryResponse(
                        item.id(), item.eventType(), item.symbol(), item.market(), item.currency(),
                        item.quantity(), item.price(), item.feeAmount(), item.realizedPnL(),
                        item.referenceId(), item.description(), item.occurredAt()
                ))
                .toList();
    }

    private static UUID extractUserId(Authentication auth) {
        return UUID.fromString(auth.getName());
    }

    @Schema(description = "Live-priced stock holding with market sign postings")
    public record HoldingItemResponse(
            String symbol,
            String name,
            String market,
            String currency,
            BigDecimal quantity,
            BigDecimal lockedQuantity,
            BigDecimal totalQuantity,
            BigDecimal avgCost,
            BigDecimal currentPrice,
            BigDecimal marketValue,
            BigDecimal costBasis,
            BigDecimal unrealizedPnl,
            BigDecimal unrealizedPnlPercent,
            BigDecimal realizedPnl,
            List<String> activeSigns
    ) {}

    @Schema(description = "Portfolio activity item (BUY, SELL, DIVIDEND, SPLIT)")
    public record PortfolioHistoryResponse(
            UUID id,
            String eventType,
            String symbol,
            String market,
            String currency,
            BigDecimal quantity,
            BigDecimal price,
            BigDecimal feeAmount,
            BigDecimal realizedPnl,
            String referenceId,
            String description,
            Instant occurredAt
    ) {}
}
