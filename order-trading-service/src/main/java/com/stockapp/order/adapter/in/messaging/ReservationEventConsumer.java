package com.stockapp.order.adapter.in.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.order.application.port.in.OrderUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ReservationEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(ReservationEventConsumer.class);
    private final OrderUseCase orderUseCase;
    private final ObjectMapper objectMapper;

    public ReservationEventConsumer(OrderUseCase orderUseCase, ObjectMapper objectMapper) {
        this.orderUseCase = orderUseCase;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = {"wallet.funds-reserved", "portfolio.shares-reserved"}, groupId = "order-trading-group")
    public void onReservationSucceeded(String message) {
        try {
            JsonNode n = objectMapper.readTree(message);
            orderUseCase.handleReservationSucceeded(
                    n.get("eventId").asText(),
                    UUID.fromString(n.get("orderId").asText())
            );
        } catch (Exception ex) {
            log.error("Failed handling reservation succeeded event: {}", message, ex);
        }
    }

    @KafkaListener(topics = {"wallet.funds-reservation-failed", "portfolio.shares-reservation-failed"}, groupId = "order-trading-group")
    public void onReservationFailed(String message) {
        try {
            JsonNode n = objectMapper.readTree(message);
            orderUseCase.handleReservationFailed(
                    n.get("eventId").asText(),
                    UUID.fromString(n.get("orderId").asText()),
                    n.path("reason").asText("Reservation failed")
            );
        } catch (Exception ex) {
            log.error("Failed handling reservation failed event: {}", message, ex);
        }
    }
}
