package com.stockapp.portfolio.adapter.out.persistence;

import com.stockapp.portfolio.application.port.out.HoldingRepositoryPort;
import com.stockapp.portfolio.domain.model.Holding;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Configuration
public class PortfolioDataInitializer {

    @Bean
    public ApplicationRunner seedDemoPortfolio(HoldingRepositoryPort holdingRepository) {
        return args -> {
            UUID demoUser = UUID.fromString("11111111-1111-1111-1111-111111111111");
            if (holdingRepository.findByUserId(demoUser).isEmpty()) {
                holdingRepository.save(new Holding(demoUser, "NVDA", "US", "USD", new BigDecimal("20"), BigDecimal.ZERO, new BigDecimal("124.50"), BigDecimal.ZERO, Instant.now()));
                holdingRepository.save(new Holding(demoUser, "AAPL", "US", "USD", new BigDecimal("15"), BigDecimal.ZERO, new BigDecimal("212.00"), BigDecimal.ZERO, Instant.now()));
                holdingRepository.save(new Holding(demoUser, "SPY", "US", "USD", new BigDecimal("8"), BigDecimal.ZERO, new BigDecimal("560.00"), BigDecimal.ZERO, Instant.now()));
                holdingRepository.save(new Holding(demoUser, "DELTA", "SET", "THB", new BigDecimal("100"), BigDecimal.ZERO, new BigDecimal("165.00"), BigDecimal.ZERO, Instant.now()));
                holdingRepository.save(new Holding(demoUser, "PTT", "SET", "THB", new BigDecimal("500"), BigDecimal.ZERO, new BigDecimal("35.00"), BigDecimal.ZERO, Instant.now()));
            }
        };
    }
}
