package com.omerfarukteam.footballteamservice.dto;

import com.omerfarukteam.footballteamservice.enums.Position;

import java.time.LocalDate;

public record MatchAppearanceResponse(
        Long id,
        Long matchId,
        LocalDate matchDate,
        Long playerId,
        Long teamId,
        String teamName,
        int minutesPlayed,
        boolean starting,
        Position position,
        int goals,
        int assists,
        int shots,
        int shotsOnTarget,
        int keyPasses,
        int tackles,
        int interceptions,
        int clearances,
        int blocks,
        int duelsWon,
        int saves,
        int goalsConceded,
        boolean cleanSheet,
        int punches,
        int yellowCards,
        int redCards,
        int fouls
) {
}
