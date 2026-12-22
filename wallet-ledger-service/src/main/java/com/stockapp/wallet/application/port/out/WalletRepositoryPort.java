package com.stockapp.wallet.application.port.out;

import com.stockapp.wallet.domain.model.LedgerEntry;
import com.stockapp.wallet.domain.model.Wallet;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletRepositoryPort {
    Optional<Wallet> findByUserId(UUID userId);
    Optional<Wallet> findByUserIdForUpdate(UUID userId);
    Wallet save(Wallet wallet);
    void appendLedger(LedgerEntry entry);
    List<LedgerEntry> findLedgerByUserId(UUID userId);
}
