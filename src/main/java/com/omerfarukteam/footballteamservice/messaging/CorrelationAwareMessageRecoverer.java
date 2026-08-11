package com.omerfarukteam.footballteamservice.messaging;

import com.omerfarukteam.footballteamservice.logging.CorrelationIdFilter;
import com.omerfarukteam.footballteamservice.logging.LogFields;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.core.NestedExceptionUtils;

import java.util.HashMap;
import java.util.Map;

public class CorrelationAwareMessageRecoverer implements MessageRecoverer {

    private static final Logger log = LoggerFactory.getLogger(CorrelationAwareMessageRecoverer.class);

    private static final String TYPE_ID_HEADER = "__TypeId__";

    private final MessageRecoverer delegate = new RejectAndDontRequeueRecoverer();
    private final FootballMetrics metrics;

    public CorrelationAwareMessageRecoverer(FootballMetrics metrics) {
        this.metrics = metrics;
    }

    @Override
    public void recover(Message message, Throwable cause) {
        MessageProperties properties = message.getMessageProperties();
        String queue = queueOf(properties);
        String correlationId = header(properties, OutboxRelay.CORRELATION_HEADER);
        Throwable rootCause = NestedExceptionUtils.getMostSpecificCause(cause);

        metrics.notificationDeadLettered(queue);

        if (correlationId != null) {
            MDC.put(CorrelationIdFilter.MDC_KEY, correlationId);
        }
        try {
            LogFields.with(fields(queue, properties, rootCause), () ->
                    log.error("Retry tükendi, mesaj DLQ'ya gönderiliyor (kuyruk={}): {}",
                            queue, rootCause.getMessage(), rootCause));
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }

        delegate.recover(message, cause);
    }

    private Map<String, String> fields(String queue, MessageProperties properties, Throwable rootCause) {
        Map<String, String> fields = new HashMap<>();
        fields.put(LogFields.COMPONENT, LogFields.RABBIT);
        fields.put(LogFields.QUEUE, queue);
        fields.put(LogFields.OUTCOME, LogFields.DEAD_LETTERED);
        fields.put(LogFields.ERROR_TYPE, rootCause.getClass().getSimpleName());
        fields.put(LogFields.ERROR_KIND, LogFields.SERVER);
        String eventType = eventTypeOf(properties);
        if (eventType != null) {
            fields.put(LogFields.EVENT_TYPE, eventType);
        }
        return fields;
    }

    private String eventTypeOf(MessageProperties properties) {
        String typeId = header(properties, TYPE_ID_HEADER);
        if (typeId != null) {
            int lastDot = typeId.lastIndexOf('.');
            return lastDot >= 0 ? typeId.substring(lastDot + 1) : typeId;
        }
        return properties != null ? properties.getReceivedRoutingKey() : null;
    }

    private String queueOf(MessageProperties properties) {
        String queue = properties != null ? properties.getConsumerQueue() : null;

        return queue != null ? queue : "unknown";
    }

    private String header(MessageProperties properties, String name) {
        if (properties == null) {
            return null;
        }
        Object value = properties.getHeader(name);
        return value != null ? value.toString() : null;
    }
}
