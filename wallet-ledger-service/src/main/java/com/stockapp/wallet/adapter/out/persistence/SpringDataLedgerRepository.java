package com.stockapp.wallet.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SpringDataLedgerRepository extends JpaRepository<LedgerEntryJpaEntity, String> {
    List<LedgerEntryJpaEntity> findTop100ByUserIdOrderByCreatedAtDesc(String userId);
}
