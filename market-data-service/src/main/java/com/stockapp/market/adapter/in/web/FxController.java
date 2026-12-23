package com.stockapp.market.adapter.in.web;

import com.stockapp.market.application.port.in.GetMarketChartUseCase;
import com.stockapp.market.domain.model.FxRate;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;

@RestController
@RequestMapping("/api/market/fx")
@Tag(name = "FX Rates", description = "Live foreign exchange rates from Yahoo Finance cached in Redis")
public class FxController {

    private final GetMarketChartUseCase chartUseCase;

    public FxController(GetMarketChartUseCase chartUseCase) {
        this.chartUseCase = chartUseCase;
    }

    @GetMapping("/{pair}")
    @Operation(summary = "Get FX exchange rate (e.g., USDTHB), cached 60s in Redis at market:fx:{pair}")
    public FxRateResponse getFxRate(@PathVariable String pair) {
        FxRate fx = chartUseCase.getFxRate(pair);
        return new FxRateResponse(fx.pair(), fx.rate(), fx.prevClose(), fx.updatedAt());
    }

    @Schema(description = "Foreign exchange rate response")
    public record FxRateResponse(
            @Schema(example = "USDTHB") String pair,
            @Schema(example = "34.0600") BigDecimal rate,
            @Schema(example = "33.9600") BigDecimal prevClose,
            Instant updatedAt
    ) {}
}
