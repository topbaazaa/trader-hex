package com.stockapp.portfolio.adapter.in.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.portfolio.application.port.in.PortfolioUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class OrderEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);
    private final PortfolioUseCase portfolioUseCase;
    private final ObjectMapper objectMapper;

    public OrderEventConsumer(PortfolioUseCase portfolioUseCase, ObjectMapper objectMapper) {
        this.portfolioUseCase = portfolioUseCase;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "order.created", groupId = "portfolio-group")
    public void onOrderCreated(String message) {
        try {
            JsonNode n = objectMapper.readTree(message);
            portfolioUseCase.handleOrderCreated(
                    n.get("eventId").asText(),
                    UUID.fromString(n.get("orderId").asText()),
                    UUID.fromString(n.get("userId").asText()),
                    n.get("symbol").asText(),
                    n.path("market").asText("US"),
                    n.path("currency").asText("USD"),
                    n.get("side").asText(),
                    new BigDecimal(n.get("quantity").asText())
            );
        } catch (Exception ex) {
            log.error("Failed processing order.created event: {}", message, ex);
        }
    }

    @KafkaListener(topics = "order.matched", groupId = "portfolio-group")
    public void onOrderMatched(String message) {
        try {
            JsonNode n = objectMapper.readTree(message);
            BigDecimal feeAmount = n.hasNonNull("feeAmount")
                    ? new BigDecimal(n.get("feeAmount").asText())
                    : BigDecimal.ZERO;
            portfolioUseCase.handleOrderMatched(
                    n.get("eventId").asText(),
                    UUID.fromString(n.get("orderId").asText()),
                    UUID.fromString(n.get("userId").asText()),
                    n.get("symbol").asText(),
                    n.path("market").asText("US"),
                    n.path("currency").asText("USD"),
                    n.get("side").asText(),
                    new BigDecimal(n.get("quantity").asText()),
                    new BigDecimal(n.get("executedPrice").asText()),
                    feeAmount
            );
        } catch (Exception ex) {
            log.error("Failed processing order.matched event: {}", message, ex);
        }
    }

    @KafkaListener(topics = "order.cancelled", groupId = "portfolio-group")
    public void onOrderCancelled(String message) {
        try {
            JsonNode n = objectMapper.readTree(message);
            portfolioUseCase.handleOrderCancelled(
                    n.get("eventId").asText(),
                    UUID.fromString(n.get("orderId").asText()),
                    UUID.fromString(n.get("userId").asText()),
                    n.get("symbol").asText(),
                    n.get("side").asText(),
                    new BigDecimal(n.get("quantity").asText())
            );
        } catch (Exception ex) {
            log.error("Failed processing order.cancelled event: {}", message, ex);
        }
    }
}
