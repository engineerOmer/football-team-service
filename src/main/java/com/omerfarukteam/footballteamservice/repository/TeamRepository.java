package com.omerfarukteam.footballteamservice.repository;

import com.omerfarukteam.footballteamservice.entity.Team;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TeamRepository extends JpaRepository<Team, Long> {

    List<Team> findByClubId(Long clubId);

    Page<Team> findByActiveTrue(Pageable pageable);

    long countByActiveTrue();
}
