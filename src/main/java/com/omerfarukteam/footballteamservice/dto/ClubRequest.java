package com.omerfarukteam.footballteamservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClubRequest(
        @NotBlank String name,
        Integer foundedYear,
        @Size(min = 2, max = 2) String country,
        String city
) {
}
