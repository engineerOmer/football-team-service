package com.omerfarukteam.footballteamservice.dto;

import com.omerfarukteam.footballteamservice.enums.Position;
import jakarta.validation.constraints.NotNull;

public record MatchAppearanceRequest(
        @NotNull Long playerId,

        Long teamId,
        Integer minutesPlayed,
        Boolean starting,
        Position position,
        Attacking attacking,
        Defensive defensive,
        Goalkeeping goalkeeping,
        Discipline discipline
) {

    public record Attacking(int goals, int assists, int shots, int shotsOnTarget, int keyPasses) {
    }

    public record Defensive(int tackles, int interceptions, int clearances, int blocks, int duelsWon) {
    }

    public record Goalkeeping(int saves, int goalsConceded, boolean cleanSheet, int punches) {
    }

    public record Discipline(int yellowCards, int redCards, int fouls) {
    }
}
