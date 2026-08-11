package com.omerfarukteam.footballteamservice.repository;

public interface TopScorerProjection {

    Long getPlayerId();

    String getFirstName();

    String getLastName();

    Long getGoals();

    Long getAssists();
}
