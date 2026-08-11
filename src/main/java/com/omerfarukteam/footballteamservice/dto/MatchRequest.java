package com.omerfarukteam.footballteamservice.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record MatchRequest(
        @NotNull Long seasonId,
        @NotNull Long homeTeamId,
        @NotNull Long awayTeamId,
        @NotNull LocalDate matchDate,
        Integer homeScore,
        Integer awayScore,
        String competition
) {
}
