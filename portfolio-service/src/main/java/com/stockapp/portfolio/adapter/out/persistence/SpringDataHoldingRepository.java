package com.stockapp.portfolio.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataHoldingRepository extends JpaRepository<HoldingJpaEntity, HoldingJpaEntity.HoldingId> {
    List<HoldingJpaEntity> findByUserIdOrderBySymbolAsc(String userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM HoldingJpaEntity h WHERE h.userId = :userId AND h.symbol = :symbol")
    Optional<HoldingJpaEntity> findByUserIdAndSymbolForUpdate(@Param("userId") String userId,
                                                              @Param("symbol") String symbol);
}
