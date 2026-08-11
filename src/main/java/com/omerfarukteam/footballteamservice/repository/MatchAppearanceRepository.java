package com.omerfarukteam.footballteamservice.repository;

import com.omerfarukteam.footballteamservice.entity.MatchAppearance;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MatchAppearanceRepository extends JpaRepository<MatchAppearance, Long> {

    boolean existsByMatchIdAndPlayerId(Long matchId, Long playerId);

    List<MatchAppearance> findByMatchIdOrderByIdAsc(Long matchId);

    List<MatchAppearance> findByPlayerIdOrderByIdAsc(Long playerId);

    Page<MatchAppearance> findByPlayerId(Long playerId, Pageable pageable);

    @Query("""
            select count(a)                                 as appearances,
                   coalesce(sum(a.minutesPlayed), 0)        as minutes,
                   coalesce(sum(a.attacking.goals), 0)      as goals,
                   coalesce(sum(a.attacking.assists), 0)    as assists,
                   coalesce(sum(a.attacking.shots), 0)      as shots,
                   coalesce(sum(a.attacking.shotsOnTarget), 0) as shotsOnTarget,
                   coalesce(sum(a.attacking.keyPasses), 0)  as keyPasses,
                   coalesce(sum(a.defensive.tackles), 0)    as tackles,
                   coalesce(sum(a.defensive.interceptions), 0) as interceptions,
                   coalesce(sum(a.defensive.clearances), 0) as clearances,
                   coalesce(sum(a.defensive.blocks), 0)     as blocks,
                   coalesce(sum(a.defensive.duelsWon), 0)   as duelsWon,
                   coalesce(sum(a.goalkeeping.saves), 0)    as saves,
                   coalesce(sum(a.goalkeeping.goalsConceded), 0) as goalsConceded,
                   coalesce(sum(case when a.goalkeeping.cleanSheet = true then 1 else 0 end), 0) as cleanSheets,
                   coalesce(sum(a.goalkeeping.punches), 0)  as punches,
                   coalesce(sum(a.discipline.yellowCards), 0) as yellowCards,
                   coalesce(sum(a.discipline.redCards), 0)  as redCards,
                   coalesce(sum(a.discipline.fouls), 0)     as fouls
            from MatchAppearance a
            where a.player.id = :playerId
              and (:seasonId is null or a.match.season.id = :seasonId)
              and (:teamId is null or a.team.id = :teamId)
            """)
    PlayerStatsProjection aggregateForPlayer(@Param("playerId") Long playerId,
                                             @Param("seasonId") Long seasonId,
                                             @Param("teamId") Long teamId);

    @Query("""
            select a.player.id                            as playerId,
                   count(a)                               as appearances,
                   coalesce(sum(a.attacking.goals), 0)    as goals,
                   coalesce(sum(a.attacking.assists), 0)  as assists
            from MatchAppearance a
            group by a.player.id
            """)
    List<PlayerSearchStats> aggregateSearchStats();

    @Query("select coalesce(sum(a.attacking.goals), 0) from MatchAppearance a")
    long sumAllGoals();

    @Query("""
            select p.id                              as playerId,
                   p.identity.firstName              as firstName,
                   p.identity.lastName               as lastName,
                   coalesce(sum(a.attacking.goals), 0)   as goals,
                   coalesce(sum(a.attacking.assists), 0) as assists
            from MatchAppearance a
              join a.player p
            where a.team.id = :teamId
              and (:seasonId is null or a.match.season.id = :seasonId)
            group by p.id, p.identity.firstName, p.identity.lastName
            order by sum(a.attacking.goals) desc, sum(a.attacking.assists) desc
            """)
    List<TopScorerProjection> topScorers(@Param("teamId") Long teamId,
                                         @Param("seasonId") Long seasonId);
}
