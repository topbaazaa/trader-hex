package com.stockapp.market.adapter.in.web;

import com.stockapp.market.application.port.in.MarketDataUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/watchlist")
@Tag(name = "Watchlist", description = "Investor personal stock watchlist")
public class WatchlistController {

    private final MarketDataUseCase marketDataUseCase;

    public WatchlistController(MarketDataUseCase marketDataUseCase) {
        this.marketDataUseCase = marketDataUseCase;
    }

    @GetMapping
    @Operation(summary = "Get current user's watchlist")
    public List<MarketController.StockResponse> list(Authentication auth) {
        return marketDataUseCase.getWatchlist(UUID.fromString(auth.getName())).stream()
                .map(MarketController.StockResponse::from).toList();
    }

    @PostMapping("/{symbol}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a stock symbol to watchlist")
    public void add(Authentication auth, @PathVariable String symbol) {
        marketDataUseCase.addToWatchlist(UUID.fromString(auth.getName()), symbol);
    }

    @DeleteMapping("/{symbol}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a stock symbol from watchlist")
    public void remove(Authentication auth, @PathVariable String symbol) {
        marketDataUseCase.removeFromWatchlist(UUID.fromString(auth.getName()), symbol);
    }
}
