package com.omerfarukteam.footballteamservice.dto;

import com.omerfarukteam.footballteamservice.enums.Position;

import java.util.List;

public record PlayerResponse(
        Long id,
        String firstName,
        String lastName,
        String nationality,
        boolean foreign,
        Position position,
        Integer shirtNumber,
        Long teamId,
        List<AddressDto> addresses,
        boolean active
) {
}
