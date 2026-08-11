package com.omerfarukteam.footballteamservice.event;

public record MatchAppearanceRecordedEvent(
        Long playerId,
        Long matchId,
        Long teamId,
        int goals,
        int assists,
        long occurredAtEpochMillis
) {
}
