package com.omerfarukteam.footballteamservice.dto;

public record TopScorerResponse(
        Long playerId,
        String firstName,
        String lastName,
        long goals,
        long assists
) {
}
