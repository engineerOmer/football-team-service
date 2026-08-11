package com.omerfarukteam.footballteamservice.repository;

import com.omerfarukteam.footballteamservice.entity.Club;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ClubRepository extends JpaRepository<Club, Long> {

    Page<Club> findByActiveTrue(Pageable pageable);
}
