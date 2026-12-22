package com.stockapp.order.adapter.out.persistence;

import com.stockapp.order.application.port.out.OrderExecutionRepositoryPort;
import com.stockapp.order.domain.model.OrderExecution;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class OrderExecutionPersistenceAdapter implements OrderExecutionRepositoryPort {

    private final SpringDataOrderExecutionRepository repository;

    public OrderExecutionPersistenceAdapter(SpringDataOrderExecutionRepository repository) {
        this.repository = repository;
    }

    @Override
    public OrderExecution save(OrderExecution execution) {
        OrderExecutionJpaEntity e = new OrderExecutionJpaEntity();
        e.setId(execution.id().toString());
        e.setOrderId(execution.orderId().toString());
        e.setExecutedQty(execution.executedQty());
        e.setExecutedPrice(execution.executedPrice());
        e.setFeeAmount(execution.feeAmount());
        e.setVatAmount(execution.vatAmount());
        e.setExecutedAt(execution.executedAt());
        OrderExecutionJpaEntity saved = repository.save(e);
        return toDomain(saved);
    }

    @Override
    public List<OrderExecution> findByOrderId(UUID orderId) {
        return repository.findByOrderIdOrderByExecutedAtAsc(orderId.toString()).stream()
                .map(this::toDomain)
                .toList();
    }

    private OrderExecution toDomain(OrderExecutionJpaEntity e) {
        return new OrderExecution(
                UUID.fromString(e.getId()), UUID.fromString(e.getOrderId()),
                e.getExecutedQty(), e.getExecutedPrice(),
                e.getFeeAmount(), e.getVatAmount(), e.getExecutedAt()
        );
    }
}
