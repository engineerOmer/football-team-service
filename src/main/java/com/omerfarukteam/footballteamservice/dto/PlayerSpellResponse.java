package com.omerfarukteam.footballteamservice.dto;

import java.time.LocalDate;

public record PlayerSpellResponse(
        Long teamId,
        String teamName,
        String clubName,
        LocalDate startDate,
        LocalDate endDate,
        boolean active
) {
}
