package com.omerfarukteam.footballteamservice.repository;

public interface PlayerSearchStats {

    Long getPlayerId();

    long getAppearances();

    long getGoals();

    long getAssists();
}
