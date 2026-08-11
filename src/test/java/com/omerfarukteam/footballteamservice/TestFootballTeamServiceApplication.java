package com.omerfarukteam.footballteamservice;

import org.springframework.boot.SpringApplication;

public class TestFootballTeamServiceApplication {

    public static void main(String[] args) {
        SpringApplication.from(FootballTeamServiceApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
