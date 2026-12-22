package com.stockapp.market.adapter.in.web;

import com.stockapp.market.application.port.in.MarketDataUseCase;
import com.stockapp.market.domain.model.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/market")
@Tag(name = "Market Data & Sign Posting", description = "Stock quotes, rankings, trading status, and sign posting endpoints")
public class MarketController {

    private final MarketDataUseCase marketDataUseCase;

    public MarketController(MarketDataUseCase marketDataUseCase) {
        this.marketDataUseCase = marketDataUseCase;
    }

    @GetMapping("/stocks")
    @Operation(summary = "List or search stocks")
    public List<StockResponse> listStocks(@RequestParam(value = "q", required = false) String query) {
        return marketDataUseCase.listStocks(query).stream().map(StockResponse::from).toList();
    }

    @GetMapping("/stocks/{symbol}")
    @Operation(summary = "Get stock details and active signs by symbol")
    public StockResponse getStock(@PathVariable String symbol) {
        return StockResponse.from(marketDataUseCase.getStock(symbol));
    }

    @GetMapping("/stocks/{symbol}/history")
    @Operation(summary = "Get historical price points for charting")
    public List<PricePoint> getHistory(@PathVariable String symbol,
                                       @RequestParam(value = "timeframe", defaultValue = "1D") String timeframe) {
        return marketDataUseCase.getHistory(symbol, timeframe);
    }

    @GetMapping("/rankings")
    @Operation(summary = "Get top gainers, losers, or most active stocks from Redis ZSET")
    public List<StockResponse> rankings(@RequestParam(value = "type", defaultValue = "gainers") String type,
                                        @RequestParam(value = "limit", defaultValue = "10") int limit) {
        return marketDataUseCase.getRankings(type, limit).stream().map(StockResponse::from).toList();
    }

    @PatchMapping("/stocks/{symbol}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update stock trading status and flags (ADMIN only)")
    @ApiResponse(responseCode = "200", description = "Updated stock state synced to MySQL and Redis market:stock:{symbol}")
    @ApiResponse(responseCode = "403", description = "Admin role required")
    public StockResponse updateStatus(@PathVariable String symbol, @Valid @RequestBody UpdateStockStateRequest req) {
        TradingStatus resolved = req.tradingStatus() != null ? req.tradingStatus() : req.status();
        return StockResponse.from(marketDataUseCase.updateStockState(
                symbol, resolved, req.cashBalanceOnly(), req.shortSellEligible(), req.parValue()
        ));
    }

    @GetMapping("/stocks/{symbol}/signs")
    @Operation(summary = "List active sign postings for a stock")
    public List<StockSignResponse> getActiveSigns(@PathVariable String symbol) {
        return marketDataUseCase.getActiveSigns(symbol).stream().map(StockSignResponse::from).toList();
    }

    @PostMapping("/stocks/{symbol}/signs")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Post a market sign (H, SP, P, XD, C, T1-T3, etc.) on a stock (ADMIN only)")
    @ApiResponse(responseCode = "201", description = "Sign posted and synced to Redis market:stock:{symbol}")
    public StockSignResponse addSign(Authentication auth,
                                     @PathVariable String symbol,
                                     @Valid @RequestBody CreateSignRequest req) {
        StockSign sign = marketDataUseCase.addSign(
                symbol, req.signCode(), req.reason(),
                req.effectiveDate(), req.expiryDate(),
                auth == null ? "admin" : auth.getName()
        );
        return StockSignResponse.from(sign);
    }

    @DeleteMapping("/stocks/{symbol}/signs/{signId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Lift/deactivate a posted sign on a stock (ADMIN only)")
    @ApiResponse(responseCode = "200", description = "Sign removed and stock flags recalculated & synced to Redis")
    public StockResponse removeSign(@PathVariable String symbol, @PathVariable Long signId) {
        return StockResponse.from(marketDataUseCase.removeSign(symbol, signId));
    }

    @Schema(description = "Request payload to update stock trading status and eligibility flags")
    public record UpdateStockStateRequest(
            @Schema(description = "Canonical trading status", example = "HALT") TradingStatus tradingStatus,
            @Schema(description = "Legacy alias for tradingStatus", deprecated = true) TradingStatus status,
            @Schema(description = "Restrict trading to CASH_BALANCE accounts only", example = "true") Boolean cashBalanceOnly,
            @Schema(description = "Allow short selling", example = "false") Boolean shortSellEligible,
            @Schema(description = "Stock par value", example = "1.0000") BigDecimal parValue
    ) {}

    @Schema(description = "Request payload to post a market surveillance or corporate action sign")
    public record CreateSignRequest(
            @NotNull @Schema(description = "Sign code (H, SP, P, XD, XR, XW, XM, XA, C, CB, CS, CC, CF, T1, T2, T3, NP, NR, NC)", example = "T1")
            SignCode signCode,
            @NotBlank @Schema(description = "Reason for posting the sign", example = "Market surveillance level 1")
            String reason,
            @Schema(description = "Effective date (defaults to today)", example = "2026-12-22")
            LocalDate effectiveDate,
            @Schema(description = "Optional expiry date", example = "2027-01-12")
            LocalDate expiryDate
    ) {}

    @Schema(description = "Posted market sign details")
    public record StockSignResponse(
            Long id,
            Long stockId,
            String signCode,
            String reason,
            LocalDate effectiveDate,
            LocalDate expiryDate,
            boolean active,
            String createdBy,
            Instant createdAt
    ) {
        public static StockSignResponse from(StockSign s) {
            return new StockSignResponse(
                    s.getId(), s.getStockId(), s.getSignCode().name(), s.getReason(),
                    s.getEffectiveDate(), s.getExpiryDate(), s.isActive(),
                    s.getCreatedBy(), s.getCreatedAt()
            );
        }
    }

    @Schema(description = "Stock quote and trading rule snapshot")
    public record StockResponse(
            Long id,
            String symbol,
            String name,
            String sector,
            String assetType,
            String market,
            String currency,
            BigDecimal price,
            BigDecimal previousClose,
            BigDecimal changeAmount,
            BigDecimal changePercent,
            long volume,
            String status,
            String tradingStatus,
            boolean cashBalanceOnly,
            boolean shortSellEligible,
            BigDecimal parValue,
            List<String> activeSigns,
            long version,
            Instant updatedAt
    ) {
        public static StockResponse from(Stock s) {
            return new StockResponse(
                    s.getId(), s.getSymbol(), s.getName(), s.getSector(), s.getAssetType(), s.getMarket(), s.getCurrency(),
                    s.getPrice(), s.getPreviousClose(), s.getChangeAmount(), s.getChangePercent(),
                    s.getVolume(), s.getLegacyStatus(), s.getTradingStatus().name(),
                    s.isCashBalanceOnly(), s.isShortSellEligible(), s.getParValue(),
                    s.getActiveSignCodes(), s.getVersion(), s.getUpdatedAt()
            );
        }
    }
}
