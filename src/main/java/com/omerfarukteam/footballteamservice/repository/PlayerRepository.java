package com.omerfarukteam.footballteamservice.repository;

import com.omerfarukteam.footballteamservice.entity.Player;
import com.omerfarukteam.footballteamservice.enums.Position;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface PlayerRepository extends JpaRepository<Player, Long> {

    List<Player> findByTeamId(Long teamId);

    List<Player> findByTeamIdAndActiveTrue(Long teamId);

    List<Player> findByActiveTrue();

    @Query("""
            select p from Player p
            left join fetch p.team t
            left join fetch t.club
            where p.active = true
            """)
    List<Player> findActiveWithTeamAndClub();

    long countByActiveTrue();

    long countByTeamIdAndActiveTrue(Long teamId);

    @Query("""
            select p.team.id as teamId, count(p) as playerCount
            from Player p
            where p.active = true and p.team.id in :teamIds
            group by p.team.id
            """)
    List<TeamPlayerCount> countActiveByTeamIds(@Param("teamIds") Collection<Long> teamIds);

    long countByTeamId(Long teamId);

    long countByTeamIdAndPosition(Long teamId, Position position);
}
