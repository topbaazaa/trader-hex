package com.stockapp.wallet.application.port.out;

import com.stockapp.wallet.domain.model.LedgerEntry;
import com.stockapp.wallet.domain.model.Wallet;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletRepositoryPort {
    List<Wallet> findAllByUserId(UUID userId);
    Optional<Wallet> findByUserIdAndCurrency(UUID userId, String currency);
    Optional<Wallet> findByUserIdAndCurrencyForUpdate(UUID userId, String currency);
    Wallet save(Wallet wallet);
    void appendLedger(LedgerEntry entry);
    List<LedgerEntry> findLedgerByUserId(UUID userId);
}
