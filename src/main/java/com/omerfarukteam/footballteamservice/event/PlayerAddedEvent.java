package com.omerfarukteam.footballteamservice.event;

import com.omerfarukteam.footballteamservice.enums.Position;

public record PlayerAddedEvent(
        Long playerId,
        String firstName,
        String lastName,
        String nationality,
        Position position,
        Integer shirtNumber,
        Long teamId,
        boolean foreign,
        long occurredAtEpochMillis
) {
}
