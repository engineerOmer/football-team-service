package com.omerfarukteam.footballteamservice.messaging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.omerfarukteam.footballteamservice.config.RabbitConfig;
import com.omerfarukteam.footballteamservice.logging.CorrelationIdFilter;
import com.omerfarukteam.footballteamservice.logging.LogFields;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("CorrelationAwareMessageRecoverer - DLQ satirinda kimlik")
class CorrelationAwareMessageRecovererTest {

    @Mock
    private FootballMetrics metrics;

    private CorrelationAwareMessageRecoverer recoverer;
    private ListAppender<ILoggingEvent> appender;
    private ch.qos.logback.classic.Logger logger;

    @BeforeEach
    void setUp() {
        recoverer = new CorrelationAwareMessageRecoverer(metrics);
        logger = (ch.qos.logback.classic.Logger)
                LoggerFactory.getLogger(CorrelationAwareMessageRecoverer.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
        MDC.clear();
    }

    @Test
    @DisplayName("DLQ satiri correlationId ve bilesen alanlarini tasir")
    void logsWithCorrelationIdFromMessageHeader() {
        recoverAndExpectRejection(message("ZINCIR-DLQ-1"));

        ILoggingEvent event = singleEvent();
        assertThat(event.getLevel()).isEqualTo(Level.ERROR);
        assertThat(event.getMDCPropertyMap())
                .containsEntry(CorrelationIdFilter.MDC_KEY, "ZINCIR-DLQ-1")
                .containsEntry(LogFields.COMPONENT, LogFields.RABBIT)
                .containsEntry(LogFields.QUEUE, RabbitConfig.PLAYER_ADDED_QUEUE)
                .containsEntry(LogFields.OUTCOME, LogFields.DEAD_LETTERED)
                .containsEntry(LogFields.ERROR_TYPE, "IllegalStateException")
                .containsEntry(LogFields.EVENT_TYPE, "PlayerAddedEvent");
    }

    @Test
    @DisplayName("MDC islem sonrasi TEMIZ (thread havuzunda kimlik sizmasin)")
    void clearsMdcAfterwards() {
        recoverAndExpectRejection(message("ZINCIR-DLQ-2"));

        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
        assertThat(MDC.get(LogFields.COMPONENT)).isNull();
        assertThat(MDC.get(LogFields.OUTCOME)).isNull();
    }

    @Test
    @DisplayName("DLQ sayaci kuyruk etiketiyle artar")
    void countsDeadLetteredMessage() {
        recoverAndExpectRejection(message("ZINCIR-DLQ-3"));

        verify(metrics).notificationDeadLettered(RabbitConfig.PLAYER_ADDED_QUEUE);
    }

    @Test
    @DisplayName("Kimlik basligi yoksa da satir basilir, patlamaz")
    void survivesMissingCorrelationHeader() {
        MessageProperties properties = new MessageProperties();
        properties.setConsumerQueue(RabbitConfig.PLAYER_ADDED_QUEUE);

        recoverAndExpectRejection(new Message("{}".getBytes(StandardCharsets.UTF_8), properties));

        ILoggingEvent event = singleEvent();
        assertThat(event.getMDCPropertyMap()).doesNotContainKey(CorrelationIdFilter.MDC_KEY);
        assertThat(event.getMDCPropertyMap()).containsEntry(LogFields.OUTCOME, LogFields.DEAD_LETTERED);
    }

    private void recoverAndExpectRejection(Message message) {
        assertThatThrownBy(() -> recoverer.recover(message, new IllegalStateException("bildirim patladi")))
                .isInstanceOf(AmqpException.class);
    }

    private Message message(String correlationId) {
        MessageProperties properties = new MessageProperties();
        properties.setConsumerQueue(RabbitConfig.PLAYER_ADDED_QUEUE);
        properties.setReceivedRoutingKey(RabbitConfig.PLAYER_ADDED_KEY);
        properties.setHeader(OutboxRelay.CORRELATION_HEADER, correlationId);
        properties.setHeader("__TypeId__",
                "com.omerfarukteam.footballteamservice.event.PlayerAddedEvent");
        return new Message("{}".getBytes(StandardCharsets.UTF_8), properties);
    }

    private ILoggingEvent singleEvent() {
        assertThat(appender.list).hasSize(1);
        return appender.list.getFirst();
    }
}
