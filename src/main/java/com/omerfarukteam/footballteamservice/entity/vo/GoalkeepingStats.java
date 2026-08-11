package com.omerfarukteam.footballteamservice.entity.vo;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class GoalkeepingStats {

    @Column(name = "saves", nullable = false)
    private int saves;

    @Column(name = "goals_conceded", nullable = false)
    private int goalsConceded;

    @Column(name = "clean_sheet", nullable = false)
    private boolean cleanSheet;

    @Column(name = "punches", nullable = false)
    private int punches;
}
