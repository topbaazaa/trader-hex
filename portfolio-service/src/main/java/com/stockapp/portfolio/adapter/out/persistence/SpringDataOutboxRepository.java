package com.stockapp.portfolio.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SpringDataOutboxRepository extends JpaRepository<OutboxEventJpaEntity, String> {
    List<OutboxEventJpaEntity> findTop50ByPublishedFalseOrderByCreatedAtAsc();
}
