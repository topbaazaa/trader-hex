package com.stockapp.order.application.port.out;

import com.stockapp.order.domain.model.OrderExecution;

import java.util.List;
import java.util.UUID;

public interface OrderExecutionRepositoryPort {
    OrderExecution save(OrderExecution execution);
    List<OrderExecution> findByOrderId(UUID orderId);
}
