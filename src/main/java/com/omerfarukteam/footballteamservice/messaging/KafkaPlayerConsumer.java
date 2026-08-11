package com.omerfarukteam.footballteamservice.messaging;

import com.omerfarukteam.footballteamservice.config.KafkaConfig;
import com.omerfarukteam.footballteamservice.event.MatchAppearanceRecordedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerAddedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerDeactivatedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerDeletedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerReactivatedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerTransferredEvent;
import com.omerfarukteam.footballteamservice.event.PlayerUpdatedEvent;
import com.omerfarukteam.footballteamservice.logging.CorrelationIdFilter;
import com.omerfarukteam.footballteamservice.logging.LogFields;
import com.omerfarukteam.footballteamservice.search.PlayerIndexService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class KafkaPlayerConsumer {

    private static final Logger log = LoggerFactory.getLogger(KafkaPlayerConsumer.class);

    private final JsonEventCodec codec;
    private final PlayerIndexService playerIndexService;
    private final NotificationPublisher notificationPublisher;

    @KafkaListener(topics = KafkaConfig.PLAYER_EVENTS_TOPIC, groupId = "football-es-projector")
    public void onPlayerEvent(@Payload String payload,
                              @Header(name = "event-type", required = false) String eventType,
                              @Header(name = OutboxRelay.CORRELATION_HEADER, required = false)
                              String correlationId) {

        if (correlationId != null) {
            MDC.put(CorrelationIdFilter.MDC_KEY, correlationId);
        }
        try {

            LogFields.with(Map.of(
                    LogFields.COMPONENT, LogFields.KAFKA,
                    LogFields.EVENT_TYPE, eventType != null ? eventType : "PlayerAdded"
            ), () -> handle(payload, eventType));
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }
    }

    private void handle(String payload, String eventType) {

        String type = eventType != null ? eventType : "PlayerAdded";

        switch (type) {
            case "PlayerAdded" -> {
                PlayerAddedEvent event = codec.fromJson(payload, PlayerAddedEvent.class);
                log.info("Kafka: PlayerAdded (id={}) -> ES projeksiyonu + bildirim", event.playerId());
                playerIndexService.reindexPlayer(event.playerId());
                notificationPublisher.publishPlayerAdded(event);
            }
            case "PlayerTransferred" -> {
                PlayerTransferredEvent event = codec.fromJson(payload, PlayerTransferredEvent.class);
                log.info("Kafka: PlayerTransferred (id={}, {} -> {}) -> ES projeksiyonu + bildirim",
                        event.playerId(), event.fromTeamId(), event.toTeamId());
                playerIndexService.reindexPlayer(event.playerId());
                notificationPublisher.publishPlayerTransferred(event);
            }
            case "PlayerDeleted" -> {
                PlayerDeletedEvent event = codec.fromJson(payload, PlayerDeletedEvent.class);
                log.info("Kafka: PlayerDeleted (id={}) -> ES dokümanı siliniyor", event.playerId());
                playerIndexService.removePlayer(event.playerId());
            }
            case "PlayerDeactivated" -> {
                PlayerDeactivatedEvent event = codec.fromJson(payload, PlayerDeactivatedEvent.class);
                log.info("Kafka: PlayerDeactivated (id={}) -> ES projeksiyonu (pasif → siliniyor)",
                        event.playerId());

                playerIndexService.reindexPlayer(event.playerId());
            }
            case "PlayerReactivated" -> {
                PlayerReactivatedEvent event = codec.fromJson(payload, PlayerReactivatedEvent.class);
                log.info("Kafka: PlayerReactivated (id={}) -> ES projeksiyonu (aktif → geri yazılıyor)",
                        event.playerId());
                playerIndexService.reindexPlayer(event.playerId());
            }
            case "PlayerUpdated" -> {
                PlayerUpdatedEvent event = codec.fromJson(payload, PlayerUpdatedEvent.class);
                log.info("Kafka: PlayerUpdated (id={}) -> ES projeksiyonu tazeleniyor", event.playerId());

                playerIndexService.reindexPlayer(event.playerId());
            }
            case "MatchAppearanceRecorded" -> {
                MatchAppearanceRecordedEvent event =
                        codec.fromJson(payload, MatchAppearanceRecordedEvent.class);
                log.info("Kafka: MatchAppearanceRecorded (player={}, maç={}) -> ES toplamları güncelleniyor",
                        event.playerId(), event.matchId());
                playerIndexService.reindexPlayer(event.playerId());
            }
            default -> log.warn("Bilinmeyen event tipi: {} (atlandı)", type);
        }
    }
}
