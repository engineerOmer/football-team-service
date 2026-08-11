package com.omerfarukteam.footballteamservice.messaging;

import com.omerfarukteam.footballteamservice.entity.OutboxEvent;
import com.omerfarukteam.footballteamservice.event.MatchAppearanceRecordedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerAddedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerDeactivatedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerDeletedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerReactivatedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerTransferredEvent;
import com.omerfarukteam.footballteamservice.event.PlayerUpdatedEvent;
import com.omerfarukteam.footballteamservice.logging.CorrelationIdFilter;
import com.omerfarukteam.footballteamservice.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OutboxWriter {

    private final OutboxEventRepository repository;
    private final JsonEventCodec codec;

    public void recordPlayerAdded(PlayerAddedEvent event) {
        record("Player", String.valueOf(event.playerId()), "PlayerAdded", event);
    }

    public void recordPlayerTransferred(PlayerTransferredEvent event) {
        record("Player", String.valueOf(event.playerId()), "PlayerTransferred", event);
    }

    public void recordPlayerDeleted(PlayerDeletedEvent event) {
        record("Player", String.valueOf(event.playerId()), "PlayerDeleted", event);
    }

    public void recordPlayerDeactivated(PlayerDeactivatedEvent event) {
        record("Player", String.valueOf(event.playerId()), "PlayerDeactivated", event);
    }

    public void recordPlayerReactivated(PlayerReactivatedEvent event) {
        record("Player", String.valueOf(event.playerId()), "PlayerReactivated", event);
    }

    public void recordPlayerUpdated(PlayerUpdatedEvent event) {
        record("Player", String.valueOf(event.playerId()), "PlayerUpdated", event);
    }

    public void recordMatchAppearance(MatchAppearanceRecordedEvent event) {
        record("Player", String.valueOf(event.playerId()), "MatchAppearanceRecorded", event);
    }

    private void record(String aggregateType, String aggregateId, String eventType, Object payload) {
        OutboxEvent outbox = new OutboxEvent();
        outbox.setAggregateType(aggregateType);
        outbox.setAggregateId(aggregateId);
        outbox.setEventType(eventType);
        outbox.setPayload(codec.toJson(payload));
        outbox.setCreatedAtEpoch(System.currentTimeMillis());
        outbox.setPublished(false);

        outbox.setCorrelationId(MDC.get(CorrelationIdFilter.MDC_KEY));
        repository.save(outbox);
    }
}
