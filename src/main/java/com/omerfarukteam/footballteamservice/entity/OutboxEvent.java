package com.omerfarukteam.footballteamservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "outbox_event")
@Getter
@Setter
@NoArgsConstructor
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aggregate_type", nullable = false, length = 50)
    private String aggregateType;

    @Column(name = "aggregate_id", length = 50)
    private String aggregateId;

    @Column(name = "event_type", nullable = false, length = 80)
    private String eventType;

    @Column(name = "payload", nullable = false, length = 2000)
    private String payload;

    @Column(name = "created_at_epoch", nullable = false)
    private long createdAtEpoch;

    @Column(name = "published", nullable = false)
    private boolean published;

    @Column(name = "published_at_epoch")
    private Long publishedAtEpoch;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;
}
