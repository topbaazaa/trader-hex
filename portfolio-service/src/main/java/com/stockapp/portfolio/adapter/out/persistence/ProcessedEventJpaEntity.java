package com.stockapp.portfolio.adapter.out.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "processed_events")
public class ProcessedEventJpaEntity {
    @Id
    @Column(name = "event_id", length = 64, nullable = false)
    private String eventId;
    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    public ProcessedEventJpaEntity() {}
    public ProcessedEventJpaEntity(String eventId, Instant processedAt) {
        this.eventId = eventId;
        this.processedAt = processedAt;
    }
}
