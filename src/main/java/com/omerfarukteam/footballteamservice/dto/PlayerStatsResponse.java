package com.omerfarukteam.footballteamservice.dto;

public record PlayerStatsResponse(
        Long playerId,
        Long seasonId,
        Long teamId,
        long appearances,
        long minutesPlayed,
        long goals,
        long assists,
        long shots,
        long shotsOnTarget,
        long keyPasses,
        long tackles,
        long interceptions,
        long clearances,
        long blocks,
        long duelsWon,
        long saves,
        long goalsConceded,
        long cleanSheets,
        long punches,
        long yellowCards,
        long redCards,
        long fouls
) {
}
