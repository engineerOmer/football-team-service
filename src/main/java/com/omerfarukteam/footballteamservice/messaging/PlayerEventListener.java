package com.omerfarukteam.footballteamservice.messaging;

import com.omerfarukteam.footballteamservice.config.RabbitConfig;
import com.omerfarukteam.footballteamservice.event.PlayerAddedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerTransferredEvent;
import com.omerfarukteam.footballteamservice.logging.CorrelationIdFilter;
import com.omerfarukteam.footballteamservice.logging.LogFields;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class PlayerEventListener {

    private static final Logger log = LoggerFactory.getLogger(PlayerEventListener.class);

    @RabbitListener(queues = RabbitConfig.PLAYER_ADDED_QUEUE)
    public void onPlayerAdded(PlayerAddedEvent event,
                              @Header(name = OutboxRelay.CORRELATION_HEADER, required = false)
                              String correlationId) {
        withCorrelation(correlationId, () -> LogFields.with(rabbitFields(
                RabbitConfig.PLAYER_ADDED_QUEUE, "PlayerAdded", event.playerId()), () -> {
            if ("FAIL".equalsIgnoreCase(event.firstName())) {
                throw new IllegalStateException("Bildirim işlenemedi (demo) -> retry sonrası DLQ");
            }
            log.info("🔔 Bildirim: {} {} (id={}) -> takım {} kadrosuna katıldı. yabancı={}",
                    event.firstName(), event.lastName(), event.playerId(), event.teamId(), event.foreign());
        }));
    }

    @RabbitListener(queues = RabbitConfig.PLAYER_TRANSFERRED_QUEUE)
    public void onPlayerTransferred(PlayerTransferredEvent event,
                                    @Header(name = OutboxRelay.CORRELATION_HEADER, required = false)
                                    String correlationId) {
        withCorrelation(correlationId, () -> LogFields.with(rabbitFields(
                RabbitConfig.PLAYER_TRANSFERRED_QUEUE, "PlayerTransferred", event.playerId()), () ->
                log.info("🔔 Bildirim: {} {} (id={}) -> {} takımından {} takımına transfer oldu ({}).",
                        event.firstName(), event.lastName(), event.playerId(),
                        event.fromTeamId(), event.toTeamId(), event.transferType())));
    }

    private Map<String, String> rabbitFields(String queue, String eventType, Long playerId) {
        return Map.of(
                LogFields.COMPONENT, LogFields.RABBIT,
                LogFields.QUEUE, queue,
                LogFields.EVENT_TYPE, eventType,
                LogFields.AGGREGATE_ID, String.valueOf(playerId));
    }

    private void withCorrelation(String correlationId, Runnable action) {
        if (correlationId != null) {
            MDC.put(CorrelationIdFilter.MDC_KEY, correlationId);
        }
        try {
            action.run();
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }
    }
}
