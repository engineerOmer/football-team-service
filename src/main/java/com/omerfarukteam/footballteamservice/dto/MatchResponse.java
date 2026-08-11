package com.omerfarukteam.footballteamservice.dto;

import java.time.LocalDate;

public record MatchResponse(
        Long id,
        Long seasonId,
        String seasonName,
        Long homeTeamId,
        String homeTeamName,
        Long awayTeamId,
        String awayTeamName,
        LocalDate matchDate,
        Integer homeScore,
        Integer awayScore,
        String competition
) {
}
