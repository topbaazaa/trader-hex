package com.stockapp.wallet.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataWalletRepository extends JpaRepository<WalletJpaEntity, String> {
    List<WalletJpaEntity> findByUserId(String userId);
    Optional<WalletJpaEntity> findByUserIdAndCurrency(String userId, String currency);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM WalletJpaEntity w WHERE w.userId = :userId AND w.currency = :currency")
    Optional<WalletJpaEntity> findByUserIdAndCurrencyForUpdate(@Param("userId") String userId,
                                                               @Param("currency") String currency);
}
