package com.omerfarukteam.footballteamservice.repository;

import com.omerfarukteam.footballteamservice.entity.Match;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MatchRepository extends JpaRepository<Match, Long> {

    List<Match> findBySeasonIdOrderByMatchDateAsc(Long seasonId);

    Page<Match> findBySeasonId(Long seasonId, Pageable pageable);
}
