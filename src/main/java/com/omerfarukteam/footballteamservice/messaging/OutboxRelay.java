package com.omerfarukteam.footballteamservice.messaging;

import com.omerfarukteam.footballteamservice.config.KafkaConfig;
import com.omerfarukteam.footballteamservice.entity.OutboxEvent;
import com.omerfarukteam.footballteamservice.logging.CorrelationIdFilter;
import com.omerfarukteam.footballteamservice.logging.LogFields;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import com.omerfarukteam.footballteamservice.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.outbox.relay.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    public static final String CORRELATION_HEADER = "correlation-id";

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final FootballMetrics metrics;

    @Scheduled(fixedDelay = 2000)
    @Transactional
    public void publishPending() {
        List<OutboxEvent> pending = repository.findTop100ByPublishedFalseOrderByIdAsc();
        int published = 0;
        for (OutboxEvent event : pending) {

            if (event.getCorrelationId() != null) {
                MDC.put(CorrelationIdFilter.MDC_KEY, event.getCorrelationId());
            }
            try {

                ProducerRecord<String, String> message = new ProducerRecord<>(
                        KafkaConfig.PLAYER_EVENTS_TOPIC, event.getAggregateId(), event.getPayload());
                message.headers().add("event-type",
                        event.getEventType().getBytes(StandardCharsets.UTF_8));
                if (event.getCorrelationId() != null) {
                    message.headers().add(CORRELATION_HEADER,
                            event.getCorrelationId().getBytes(StandardCharsets.UTF_8));
                }
                kafkaTemplate.send(message).get(5, TimeUnit.SECONDS);
                event.setPublished(true);
                event.setPublishedAtEpoch(System.currentTimeMillis());
                published++;
            } catch (Exception ex) {
                LogFields.with(Map.of(
                        LogFields.COMPONENT, LogFields.OUTBOX,
                        LogFields.EVENT_TYPE, event.getEventType(),
                        LogFields.AGGREGATE_ID, String.valueOf(event.getAggregateId())
                ), () -> log.warn("Outbox relay: Kafka'ya gönderilemedi (id={}): {}",
                        event.getId(), ex.getMessage()));
                metrics.outboxFailure();
                break;
            } finally {
                MDC.remove(CorrelationIdFilter.MDC_KEY);
            }
        }
        metrics.outboxPublished(published);
    }
}
