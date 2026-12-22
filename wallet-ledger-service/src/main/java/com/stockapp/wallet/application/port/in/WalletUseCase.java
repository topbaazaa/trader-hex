package com.stockapp.wallet.application.port.in;

import com.stockapp.wallet.domain.model.LedgerEntry;
import com.stockapp.wallet.domain.model.Wallet;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface WalletUseCase {
    Wallet getWallet(UUID userId);
    Wallet deposit(UUID userId, BigDecimal amount, String description);
    Wallet withdraw(UUID userId, BigDecimal amount, String description);
    List<LedgerEntry> getLedger(UUID userId);
    void handleOrderCreated(String eventId, UUID orderId, UUID userId, String symbol,
                            String side, BigDecimal totalAmount, BigDecimal feeAmount);
    void handleOrderMatched(String eventId, UUID orderId, UUID userId, String symbol,
                            String side, BigDecimal reservedAmount, BigDecimal executedAmount, BigDecimal feeAmount);
    void handleOrderCancelled(String eventId, UUID orderId, UUID userId, String symbol,
                              String side, BigDecimal reservedAmount);
}
