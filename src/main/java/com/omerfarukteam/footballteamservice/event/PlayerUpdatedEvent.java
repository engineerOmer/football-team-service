package com.omerfarukteam.footballteamservice.event;

public record PlayerUpdatedEvent(
        Long playerId,
        Long teamId,
        long occurredAtEpochMillis
) {
}
