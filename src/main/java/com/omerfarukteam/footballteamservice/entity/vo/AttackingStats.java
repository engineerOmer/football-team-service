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
public class AttackingStats {

    @Column(name = "goals", nullable = false)
    private int goals;

    @Column(name = "assists", nullable = false)
    private int assists;

    @Column(name = "shots", nullable = false)
    private int shots;

    @Column(name = "shots_on_target", nullable = false)
    private int shotsOnTarget;

    @Column(name = "key_passes", nullable = false)
    private int keyPasses;
}
