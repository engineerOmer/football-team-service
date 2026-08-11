package com.omerfarukteam.footballteamservice.event;

import com.omerfarukteam.footballteamservice.enums.Position;

public record PlayerTransferredEvent(
        Long playerId,
        String firstName,
        String lastName,
        String nationality,
        Position position,
        Integer shirtNumber,
        Long fromTeamId,
        Long toTeamId,
        boolean foreign,
        String transferType,
        long occurredAtEpochMillis
) {
}
