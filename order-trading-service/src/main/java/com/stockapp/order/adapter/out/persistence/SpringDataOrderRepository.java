package com.stockapp.order.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SpringDataOrderRepository extends JpaRepository<OrderJpaEntity, String> {
    Optional<OrderJpaEntity> findByUserIdAndIdempotencyKey(String userId, String idempotencyKey);
    List<OrderJpaEntity> findByUserIdOrderByCreatedAtDesc(String userId);
    List<OrderJpaEntity> findByStatusAndOrderTypeOrderByCreatedAtAsc(String status, String orderType);
}
