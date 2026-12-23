package com.stockapp.wallet.adapter.out.persistence;

import com.stockapp.wallet.application.port.in.WalletUseCase;
import com.stockapp.wallet.application.port.out.WalletRepositoryPort;
import com.stockapp.wallet.domain.model.Currency;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.UUID;

@Configuration
public class WalletDataInitializer {

    @Bean
    public ApplicationRunner seedDemoWallet(WalletRepositoryPort walletRepository, WalletUseCase walletUseCase) {
        return args -> {
            UUID demoUserId = UUID.fromString("11111111-1111-1111-1111-111111111111");
            if (walletRepository.findByUserIdAndCurrency(demoUserId, Currency.USD.name()).isEmpty()) {
                walletUseCase.deposit(demoUserId, Currency.USD, new BigDecimal("25000.00"), "Initial demo USD funding");
            }
            if (walletRepository.findByUserIdAndCurrency(demoUserId, Currency.THB.name()).isEmpty()) {
                walletUseCase.deposit(demoUserId, Currency.THB, new BigDecimal("500000.00"), "Initial demo THB funding");
            }
        };
    }
}
