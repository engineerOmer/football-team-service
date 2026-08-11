package com.omerfarukteam.footballteamservice.event;

public record PlayerDeactivatedEvent(
        Long playerId,
        Long teamId,
        long occurredAtEpochMillis
) {
}
