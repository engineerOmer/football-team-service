package com.omerfarukteam.footballteamservice.entity;

import com.omerfarukteam.footballteamservice.entity.vo.AttackingStats;
import com.omerfarukteam.footballteamservice.entity.vo.DefensiveStats;
import com.omerfarukteam.footballteamservice.entity.vo.DisciplineStats;
import com.omerfarukteam.footballteamservice.entity.vo.GoalkeepingStats;
import com.omerfarukteam.footballteamservice.enums.Position;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "match_appearance")
@Getter
@Setter
@NoArgsConstructor
public class MatchAppearance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @Column(name = "minutes_played", nullable = false)
    private int minutesPlayed;

    @Column(name = "starting", nullable = false)
    private boolean starting;

    @Enumerated(EnumType.STRING)
    @Column(name = "position", length = 20)
    private Position position;

    @Embedded
    private AttackingStats attacking = new AttackingStats();

    @Embedded
    private DefensiveStats defensive = new DefensiveStats();

    @Embedded
    private GoalkeepingStats goalkeeping = new GoalkeepingStats();

    @Embedded
    private DisciplineStats discipline = new DisciplineStats();
}
