package com.stockapp.wallet.application.port.in;

import com.stockapp.wallet.domain.model.Currency;
import com.stockapp.wallet.domain.model.LedgerEntry;
import com.stockapp.wallet.domain.model.Wallet;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface WalletUseCase {
    List<Wallet> getWallets(UUID userId);
    Wallet getWallet(UUID userId, Currency currency);
    Wallet deposit(UUID userId, Currency currency, BigDecimal amount, String description);
    Wallet withdraw(UUID userId, Currency currency, BigDecimal amount, String description);
    ExchangeResult exchange(UUID userId, Currency fromCurrency, Currency toCurrency, BigDecimal amount);
    List<LedgerEntry> getLedger(UUID userId);
    void handleOrderCreated(String eventId, UUID orderId, UUID userId, String symbol,
                            String side, String currency, BigDecimal totalAmount, BigDecimal feeAmount);
    void handleOrderMatched(String eventId, UUID orderId, UUID userId, String symbol,
                            String side, String currency, BigDecimal reservedAmount,
                            BigDecimal executedAmount, BigDecimal feeAmount);
    void handleOrderCancelled(String eventId, UUID orderId, UUID userId, String symbol,
                              String side, String currency, BigDecimal reservedAmount);

    record ExchangeResult(
            String fromCurrency,
            String toCurrency,
            BigDecimal debitedAmount,
            BigDecimal creditedAmount,
            BigDecimal fxRate,
            Wallet sourceWallet,
            Wallet targetWallet
    ) {}
}
