package com.omerfarukteam.footballteamservice.config;

import com.omerfarukteam.footballteamservice.messaging.CorrelationAwareMessageRecoverer;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "football.events";
    public static final String DLX = "football.events.dlx";
    public static final String PLAYER_ADDED_QUEUE = "player.added.queue";
    public static final String PLAYER_ADDED_DLQ = "player.added.dlq";
    public static final String PLAYER_ADDED_KEY = "player.added";

    public static final String PLAYER_TRANSFERRED_QUEUE = "player.transferred.queue";
    public static final String PLAYER_TRANSFERRED_DLQ = "player.transferred.dlq";
    public static final String PLAYER_TRANSFERRED_KEY = "player.transferred";

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX);
    }

    @Bean
    Queue playerAddedQueue() {
        return QueueBuilder.durable(PLAYER_ADDED_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", PLAYER_ADDED_KEY)
                .build();
    }

    @Bean
    Queue playerAddedDlq() {
        return QueueBuilder.durable(PLAYER_ADDED_DLQ).build();
    }

    @Bean
    Binding playerAddedBinding() {
        return BindingBuilder.bind(playerAddedQueue()).to(eventsExchange()).with(PLAYER_ADDED_KEY);
    }

    @Bean
    Binding dlqBinding() {
        return BindingBuilder.bind(playerAddedDlq()).to(deadLetterExchange()).with(PLAYER_ADDED_KEY);
    }

    @Bean
    Queue playerTransferredQueue() {
        return QueueBuilder.durable(PLAYER_TRANSFERRED_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", PLAYER_TRANSFERRED_KEY)
                .build();
    }

    @Bean
    Queue playerTransferredDlq() {
        return QueueBuilder.durable(PLAYER_TRANSFERRED_DLQ).build();
    }

    @Bean
    Binding playerTransferredBinding() {
        return BindingBuilder.bind(playerTransferredQueue()).to(eventsExchange()).with(PLAYER_TRANSFERRED_KEY);
    }

    @Bean
    Binding transferredDlqBinding() {
        return BindingBuilder.bind(playerTransferredDlq()).to(deadLetterExchange()).with(PLAYER_TRANSFERRED_KEY);
    }

    @Bean
    MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    MessageRecoverer correlationAwareMessageRecoverer(FootballMetrics metrics) {
        return new CorrelationAwareMessageRecoverer(metrics);
    }
}
