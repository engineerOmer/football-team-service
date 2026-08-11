package com.omerfarukteam.footballteamservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FootballTeamServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FootballTeamServiceApplication.class, args);
    }

}
