package com.omerfarukteam.footballteamservice.repository;

public interface PlayerStatsProjection {

    Long getAppearances();

    Long getMinutes();

    Long getGoals();

    Long getAssists();

    Long getShots();

    Long getShotsOnTarget();

    Long getKeyPasses();

    Long getTackles();

    Long getInterceptions();

    Long getClearances();

    Long getBlocks();

    Long getDuelsWon();

    Long getSaves();

    Long getGoalsConceded();

    Long getCleanSheets();

    Long getPunches();

    Long getYellowCards();

    Long getRedCards();

    Long getFouls();
}
