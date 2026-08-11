package com.omerfarukteam.footballteamservice.dto;

import java.time.LocalDate;

public record SeasonResponse(
        Long id,
        String name,
        LocalDate startDate,
        LocalDate endDate
) {
}
