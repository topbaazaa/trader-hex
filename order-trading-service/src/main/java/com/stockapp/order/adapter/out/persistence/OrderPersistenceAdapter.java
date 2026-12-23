package com.stockapp.order.adapter.out.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.order.application.port.out.OrderRepositoryPort;
import com.stockapp.order.domain.model.AccountType;
import com.stockapp.order.domain.model.Order;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class OrderPersistenceAdapter implements OrderRepositoryPort {

    private static final TypeReference<List<String>> LIST_STRING_TYPE = new TypeReference<>() {};
    private final SpringDataOrderRepository repository;
    private final ObjectMapper objectMapper;

    public OrderPersistenceAdapter(SpringDataOrderRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public Order save(Order order) {
        return toDomain(repository.save(toEntity(order)));
    }

    @Override
    public Optional<Order> findById(UUID id) {
        return repository.findById(id.toString()).map(this::toDomain);
    }

    @Override
    public Optional<Order> findByUserIdAndIdempotencyKey(UUID userId, String key) {
        return repository.findByUserIdAndIdempotencyKey(userId.toString(), key).map(this::toDomain);
    }

    @Override
    public List<Order> findByUserIdOrderByCreatedAtDesc(UUID userId) {
        return repository.findByUserIdOrderByCreatedAtDesc(userId.toString()).stream()
                .map(this::toDomain).toList();
    }

    @Override
    public List<Order> findOpenLimitOrders() {
        return repository.findByStatusAndOrderTypeOrderByCreatedAtAsc(
                        Order.Status.OPEN.name(),
                        Order.OrderType.LIMIT.name()
                ).stream()
                .map(this::toDomain)
                .toList();
    }

    private Order toDomain(OrderJpaEntity e) {
        List<String> signs = List.of();
        if (e.getAppliedSignsJson() != null && !e.getAppliedSignsJson().isBlank()) {
            try {
                signs = objectMapper.readValue(e.getAppliedSignsJson(), LIST_STRING_TYPE);
            } catch (Exception ignored) {
                signs = List.of();
            }
        }
        return new Order(
                UUID.fromString(e.getId()), UUID.fromString(e.getUserId()),
                e.getSymbol(), e.getMarket(), e.getCurrency(), e.getRequestedAmount(),
                Order.Side.valueOf(e.getSide()), Order.OrderType.valueOf(e.getOrderType()),
                AccountType.valueOf(e.getAccountType()), e.getQuantity(), e.getFilledQuantity(),
                e.getLimitPrice(), e.getEstimatedPrice(), e.getExecutedPrice(),
                e.getFeeAmount(), e.getTotalAmount(), e.getIdempotencyKey(),
                signs, Order.Status.valueOf(e.getStatus()),
                e.getRejectReason(), e.getVersion(), e.getCreatedAt(), e.getUpdatedAt()
        );
    }

    private OrderJpaEntity toEntity(Order o) {
        Optional<OrderJpaEntity> existingOpt = repository.findById(o.getId().toString());
        if (existingOpt.isPresent() && existingOpt.get().getVersion() != o.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(OrderJpaEntity.class, o.getId().toString());
        }
        OrderJpaEntity e = existingOpt.orElseGet(OrderJpaEntity::new);
        e.setId(o.getId().toString());
        e.setUserId(o.getUserId().toString());
        e.setSymbol(o.getSymbol());
        e.setMarket(o.getMarket());
        e.setCurrency(o.getCurrency());
        e.setRequestedAmount(o.getRequestedAmount());
        e.setSide(o.getSide().name());
        e.setOrderType(o.getOrderType().name());
        e.setAccountType(o.getAccountType().name());
        e.setQuantity(o.getQuantity());
        e.setFilledQuantity(o.getFilledQuantity());
        e.setLimitPrice(o.getLimitPrice());
        e.setEstimatedPrice(o.getEstimatedPrice());
        e.setExecutedPrice(o.getExecutedPrice());
        e.setFeeAmount(o.getFeeAmount());
        e.setTotalAmount(o.getTotalAmount());
        e.setIdempotencyKey(o.getIdempotencyKey());
        try {
            e.setAppliedSignsJson(objectMapper.writeValueAsString(o.getAppliedSigns()));
        } catch (Exception ex) {
            e.setAppliedSignsJson("[]");
        }
        e.setStatus(o.getStatus().name());
        e.setRejectReason(o.getRejectReason());
        e.setCreatedAt(o.getCreatedAt());
        e.setUpdatedAt(o.getUpdatedAt());
        return e;
    }
}
