package com.omerfarukteam.footballteamservice.event;

public record PlayerDeletedEvent(
        Long playerId,
        Long teamId,
        long occurredAtEpochMillis
) {
}
