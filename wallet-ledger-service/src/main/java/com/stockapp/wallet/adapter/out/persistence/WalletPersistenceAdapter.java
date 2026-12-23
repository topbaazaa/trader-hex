package com.stockapp.wallet.adapter.out.persistence;

import com.stockapp.wallet.application.port.out.WalletRepositoryPort;
import com.stockapp.wallet.domain.model.LedgerEntry;
import com.stockapp.wallet.domain.model.Wallet;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class WalletPersistenceAdapter implements WalletRepositoryPort {

    private final SpringDataWalletRepository walletRepo;
    private final SpringDataLedgerRepository ledgerRepo;

    public WalletPersistenceAdapter(SpringDataWalletRepository walletRepo,
                                    SpringDataLedgerRepository ledgerRepo) {
        this.walletRepo = walletRepo;
        this.ledgerRepo = ledgerRepo;
    }

    @Override
    public List<Wallet> findAllByUserId(UUID userId) {
        return walletRepo.findByUserId(userId.toString()).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<Wallet> findByUserIdAndCurrency(UUID userId, String currency) {
        return walletRepo.findByUserIdAndCurrency(userId.toString(), currency).map(this::toDomain);
    }

    @Override
    public Optional<Wallet> findByUserIdAndCurrencyForUpdate(UUID userId, String currency) {
        return walletRepo.findByUserIdAndCurrencyForUpdate(userId.toString(), currency).map(this::toDomain);
    }

    @Override
    public Wallet save(Wallet wallet) {
        WalletJpaEntity entity = walletRepo.findByUserIdAndCurrency(wallet.getUserId().toString(), wallet.getCurrency())
                .orElseGet(() -> {
                    WalletJpaEntity fresh = new WalletJpaEntity();
                    fresh.setId(wallet.getId().toString());
                    return fresh;
                });
        entity.setUserId(wallet.getUserId().toString());
        entity.setCurrency(wallet.getCurrency());
        entity.setAvailableBalance(wallet.getAvailableBalance());
        entity.setLockedBalance(wallet.getLockedBalance());
        entity.setUpdatedAt(wallet.getUpdatedAt());
        return toDomain(walletRepo.save(entity));
    }

    @Override
    public void appendLedger(LedgerEntry entry) {
        LedgerEntryJpaEntity e = new LedgerEntryJpaEntity();
        e.setId(entry.id().toString());
        e.setUserId(entry.userId().toString());
        e.setEntryType(entry.entryType());
        e.setCurrency(entry.currency());
        e.setDirection(entry.direction());
        e.setAmount(entry.amount());
        e.setBalanceBefore(entry.balanceBefore());
        e.setBalanceAfter(entry.balanceAfter());
        e.setFxRate(entry.fxRate());
        e.setReferenceId(entry.referenceId());
        e.setDescription(entry.description());
        e.setCreatedAt(entry.createdAt());
        ledgerRepo.save(e);
    }

    @Override
    public List<LedgerEntry> findLedgerByUserId(UUID userId) {
        return ledgerRepo.findTop100ByUserIdOrderByCreatedAtDesc(userId.toString()).stream()
                .map(e -> new LedgerEntry(
                        UUID.fromString(e.getId()), UUID.fromString(e.getUserId()),
                        e.getEntryType(), e.getCurrency(), e.getDirection(), e.getAmount(),
                        e.getBalanceBefore(), e.getBalanceAfter(), e.getFxRate(),
                        e.getReferenceId(), e.getDescription(), e.getCreatedAt()
                )).toList();
    }

    private Wallet toDomain(WalletJpaEntity e) {
        return new Wallet(UUID.fromString(e.getId()), UUID.fromString(e.getUserId()),
                e.getAvailableBalance(), e.getLockedBalance(), e.getCurrency(),
                e.getVersion(), e.getUpdatedAt());
    }
}
