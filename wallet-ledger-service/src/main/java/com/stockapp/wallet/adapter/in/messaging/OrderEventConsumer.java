package com.stockapp.wallet.adapter.in.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.wallet.application.port.in.WalletUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class OrderEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);
    private final WalletUseCase walletUseCase;
    private final ObjectMapper objectMapper;

    public OrderEventConsumer(WalletUseCase walletUseCase, ObjectMapper objectMapper) {
        this.walletUseCase = walletUseCase;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "order.created", groupId = "wallet-ledger-group")
    public void onOrderCreated(String message) {
        try {
            JsonNode n = objectMapper.readTree(message);
            walletUseCase.handleOrderCreated(
                    n.get("eventId").asText(),
                    UUID.fromString(n.get("orderId").asText()),
                    UUID.fromString(n.get("userId").asText()),
                    n.get("symbol").asText(),
                    n.get("side").asText(),
                    n.path("currency").asText("USD"),
                    new BigDecimal(n.get("totalAmount").asText()),
                    new BigDecimal(n.get("feeAmount").asText())
            );
        } catch (Exception ex) {
            log.error("Failed processing order.created event: {}", message, ex);
        }
    }

    @KafkaListener(topics = "order.matched", groupId = "wallet-ledger-group")
    public void onOrderMatched(String message) {
        try {
            JsonNode n = objectMapper.readTree(message);
            walletUseCase.handleOrderMatched(
                    n.get("eventId").asText(),
                    UUID.fromString(n.get("orderId").asText()),
                    UUID.fromString(n.get("userId").asText()),
                    n.get("symbol").asText(),
                    n.get("side").asText(),
                    n.path("currency").asText("USD"),
                    new BigDecimal(n.get("reservedAmount").asText()),
                    new BigDecimal(n.get("executedAmount").asText()),
                    new BigDecimal(n.get("feeAmount").asText())
            );
        } catch (Exception ex) {
            log.error("Failed processing order.matched event: {}", message, ex);
        }
    }

    @KafkaListener(topics = "order.cancelled", groupId = "wallet-ledger-group")
    public void onOrderCancelled(String message) {
        try {
            JsonNode n = objectMapper.readTree(message);
            walletUseCase.handleOrderCancelled(
                    n.get("eventId").asText(),
                    UUID.fromString(n.get("orderId").asText()),
                    UUID.fromString(n.get("userId").asText()),
                    n.get("symbol").asText(),
                    n.get("side").asText(),
                    n.path("currency").asText("USD"),
                    new BigDecimal(n.get("reservedAmount").asText())
            );
        } catch (Exception ex) {
            log.error("Failed processing order.cancelled event: {}", message, ex);
        }
    }
}
