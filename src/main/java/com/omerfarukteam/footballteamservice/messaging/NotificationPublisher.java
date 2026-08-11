package com.omerfarukteam.footballteamservice.messaging;

import com.omerfarukteam.footballteamservice.config.RabbitConfig;
import com.omerfarukteam.footballteamservice.event.PlayerAddedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerTransferredEvent;
import com.omerfarukteam.footballteamservice.logging.CorrelationIdFilter;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NotificationPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publishPlayerAdded(PlayerAddedEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.PLAYER_ADDED_KEY, event,
                this::withCorrelationId);
    }

    public void publishPlayerTransferred(PlayerTransferredEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.PLAYER_TRANSFERRED_KEY, event,
                this::withCorrelationId);
    }

    private Message withCorrelationId(Message message) {
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (correlationId != null) {
            message.getMessageProperties().setHeader(OutboxRelay.CORRELATION_HEADER, correlationId);
        }
        return message;
    }
}
