package com.stockapp.market.adapter.in.web;

import com.stockapp.market.application.port.in.GetMarketChartUseCase;
import com.stockapp.market.domain.model.StockCandle;
import com.stockapp.market.domain.model.StockQuote;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/market/stocks")
@Tag(name = "External Market Charts (Yahoo Finance)", description = "Real OHLCV candlesticks and quotes cached in Redis")
public class MarketChartController {

    private final GetMarketChartUseCase chartUseCase;

    public MarketChartController(GetMarketChartUseCase chartUseCase) {
        this.chartUseCase = chartUseCase;
    }

    @GetMapping("/{symbol}/quote")
    @Operation(
            summary = "Get real stock quote from Yahoo Finance (cached 60s in Redis)",
            description = "Accepts SET tickers without .BK (e.g. PTT, DELTA, KBANK, ADVANC, AOT, BBL, SCB), SET index (mapped to ^SET.BK), and US tickers (AAPL, NVDA)."
    )
    @ApiResponse(responseCode = "200", description = "Quote fetched successfully")
    @ApiResponse(responseCode = "404", description = "Symbol not found on Yahoo Finance")
    @ApiResponse(responseCode = "502", description = "External market provider error")
    public StockQuoteResponse getQuote(
            @Parameter(description = "Ticker symbol (e.g., DELTA, PTT, SET, AAPL)", example = "DELTA")
            @PathVariable String symbol) {
        return StockQuoteResponse.from(chartUseCase.getQuote(symbol));
    }

    @GetMapping("/{symbol}/candles")
    @Operation(
            summary = "Get real OHLCV candlestick data from Yahoo Finance (cached 5m in Redis)",
            description = "Common combinations: 5m/1d, 15m/5d, 1d/1mo, 1d/3mo, 1d/1y"
    )
    @ApiResponse(responseCode = "200", description = "List of OHLCV candlesticks with Unix epoch timestamps")
    @ApiResponse(responseCode = "400", description = "Unsupported interval or range")
    @ApiResponse(responseCode = "404", description = "Symbol not found on Yahoo Finance")
    public List<StockCandleResponse> getCandles(
            @Parameter(description = "Ticker symbol", example = "DELTA.BK")
            @PathVariable String symbol,
            @Parameter(description = "Candle interval (5m, 15m, 30m, 1h, 1d, 1wk, 1mo)", example = "1d")
            @RequestParam(value = "interval", defaultValue = "1d") String interval,
            @Parameter(description = "Lookback range (1d, 5d, 1mo, 3mo, 6mo, 1y, 5y)", example = "1mo")
            @RequestParam(value = "range", defaultValue = "1mo") String range) {
        return chartUseCase.getCandles(symbol, interval, range).stream()
                .map(StockCandleResponse::from)
                .toList();
    }

    @Schema(description = "Real-time or delayed stock quote")
    public record StockQuoteResponse(
            @Schema(example = "DELTA.BK") String symbol,
            @Schema(example = "178.0000") BigDecimal lastPrice,
            @Schema(example = "177.0000") BigDecimal prevClose,
            @Schema(example = "1.0000") BigDecimal change,
            @Schema(example = "0.5650") BigDecimal changePercent,
            @Schema(example = "THB") String currency
    ) {
        static StockQuoteResponse from(StockQuote q) {
            return new StockQuoteResponse(q.symbol(), q.lastPrice(), q.prevClose(), q.change(), q.changePercent(), q.currency());
        }
    }

    @Schema(description = "OHLCV candlestick bar for TradingView Lightweight Charts")
    public record StockCandleResponse(
            @Schema(description = "Unix timestamp in seconds", example = "1766000000") long time,
            @Schema(example = "176.5000") BigDecimal open,
            @Schema(example = "179.0000") BigDecimal high,
            @Schema(example = "175.0000") BigDecimal low,
            @Schema(example = "178.0000") BigDecimal close,
            @Schema(example = "12540000") long volume
    ) {
        static StockCandleResponse from(StockCandle c) {
            return new StockCandleResponse(c.time(), c.open(), c.high(), c.low(), c.close(), c.volume());
        }
    }
}
