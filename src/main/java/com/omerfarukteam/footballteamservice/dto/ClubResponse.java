package com.omerfarukteam.footballteamservice.dto;

public record ClubResponse(
        Long id,
        String name,
        Integer foundedYear,
        String country,
        String city,
        boolean active
) {
}
