package com.omerfarukteam.footballteamservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class KafkaConfig {

    public static final String PLAYER_EVENTS_TOPIC = "player-events";

    @Bean
    NewTopic playerEventsTopic() {
        return TopicBuilder.name(PLAYER_EVENTS_TOPIC).partitions(1).replicas(1).build();
    }
}
