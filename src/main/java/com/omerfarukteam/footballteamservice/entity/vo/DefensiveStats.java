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
public class DefensiveStats {

    @Column(name = "tackles", nullable = false)
    private int tackles;

    @Column(name = "interceptions", nullable = false)
    private int interceptions;

    @Column(name = "clearances", nullable = false)
    private int clearances;

    @Column(name = "blocks", nullable = false)
    private int blocks;

    @Column(name = "duels_won", nullable = false)
    private int duelsWon;
}
