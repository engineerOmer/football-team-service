package com.omerfarukteam.footballteamservice.event;

public record PlayerReactivatedEvent(
        Long playerId,
        Long teamId,
        long occurredAtEpochMillis
) {
}
