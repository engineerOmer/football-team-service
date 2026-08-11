package com.omerfarukteam.footballteamservice.repository;

import com.omerfarukteam.footballteamservice.entity.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TransferRepository extends JpaRepository<Transfer, Long> {

    List<Transfer> findByPlayerIdOrderByTransferDateAsc(Long playerId);
}
