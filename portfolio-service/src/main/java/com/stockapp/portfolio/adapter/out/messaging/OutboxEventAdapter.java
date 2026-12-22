package com.stockapp.portfolio.adapter.out.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.portfolio.adapter.out.persistence.OutboxEventJpaEntity;
import com.stockapp.portfolio.adapter.out.persistence.ProcessedEventJpaEntity;
import com.stockapp.portfolio.adapter.out.persistence.SpringDataOutboxRepository;
import com.stockapp.portfolio.adapter.out.persistence.SpringDataProcessedEventRepository;
import com.stockapp.portfolio.application.port.out.OutboxEventPort;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
public class OutboxEventAdapter implements OutboxEventPort {

    private final SpringDataOutboxRepository outboxRepo;
    private final SpringDataProcessedEventRepository processedRepo;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public OutboxEventAdapter(SpringDataOutboxRepository outboxRepo,
                              SpringDataProcessedEventRepository processedRepo,
                              KafkaTemplate<String, String> kafkaTemplate,
                              ObjectMapper objectMapper) {
        this.outboxRepo = outboxRepo;
        this.processedRepo = processedRepo;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void enqueue(String topic, String key, Object payload) {
        try {
            OutboxEventJpaEntity entity = new OutboxEventJpaEntity();
            entity.setId(UUID.randomUUID().toString());
            entity.setTopic(topic);
            entity.setEventKey(key);
            entity.setPayload(objectMapper.writeValueAsString(payload));
            entity.setPublished(false);
            entity.setCreatedAt(Instant.now());
            outboxRepo.save(entity);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize outbox payload", ex);
        }
    }

    @Override
    public boolean markEventProcessed(String eventId) {
        if (eventId == null || processedRepo.existsById(eventId)) {
            return false;
        }
        processedRepo.save(new ProcessedEventJpaEntity(eventId, Instant.now()));
        return true;
    }

    @Scheduled(fixedDelay = 500)
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEventJpaEntity> pending = outboxRepo.findTop50ByPublishedFalseOrderByCreatedAtAsc();
        for (OutboxEventJpaEntity event : pending) {
            kafkaTemplate.send(event.getTopic(), event.getEventKey(), event.getPayload());
            event.setPublished(true);
            outboxRepo.save(event);
        }
    }
}
