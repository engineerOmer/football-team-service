package com.omerfarukteam.footballteamservice.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

public record SeasonRequest(
        @NotBlank String name,
        LocalDate startDate,
        LocalDate endDate
) {
}
