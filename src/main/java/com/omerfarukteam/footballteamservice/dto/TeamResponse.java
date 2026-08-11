package com.omerfarukteam.footballteamservice.dto;

import com.omerfarukteam.footballteamservice.enums.TeamCategory;

public record TeamResponse(
        Long id,
        String name,
        TeamCategory category,
        Long clubId,
        int playerCount,
        boolean active
) {
}
