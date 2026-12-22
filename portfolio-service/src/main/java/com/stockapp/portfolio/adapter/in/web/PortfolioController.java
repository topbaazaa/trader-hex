package com.stockapp.portfolio.adapter.in.web;

import com.stockapp.portfolio.application.port.in.PortfolioUseCase;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/portfolio")
@Tag(name = "Portfolio", description = "Holdings, weighted average cost, and unrealized P&L")
public class PortfolioController {

    private final PortfolioUseCase portfolioUseCase;

    public PortfolioController(PortfolioUseCase portfolioUseCase) {
        this.portfolioUseCase = portfolioUseCase;
    }

    @GetMapping
    public PortfolioUseCase.PortfolioSummary getMyPortfolio(Authentication auth) {
        return portfolioUseCase.getPortfolio(UUID.fromString(auth.getName()));
    }
}
