package com.omerfarukteam.footballteamservice.repository;

import com.omerfarukteam.footballteamservice.entity.PlayerSpell;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlayerSpellRepository extends JpaRepository<PlayerSpell, Long> {

    List<PlayerSpell> findByPlayerIdOrderByStartDateAscIdAsc(Long playerId);

    Optional<PlayerSpell> findByPlayerIdAndEndDateIsNull(Long playerId);
}
