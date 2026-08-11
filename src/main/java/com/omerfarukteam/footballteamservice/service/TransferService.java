package com.omerfarukteam.footballteamservice.service;

import com.omerfarukteam.footballteamservice.dto.PlayerResponse;
import com.omerfarukteam.footballteamservice.dto.TransferRequest;
import com.omerfarukteam.footballteamservice.entity.Player;
import com.omerfarukteam.footballteamservice.entity.PlayerSpell;
import com.omerfarukteam.footballteamservice.entity.Team;
import com.omerfarukteam.footballteamservice.entity.Transfer;
import com.omerfarukteam.footballteamservice.event.PlayerTransferredEvent;
import com.omerfarukteam.footballteamservice.exception.SquadRuleViolationException;
import com.omerfarukteam.footballteamservice.mapper.PlayerMapper;
import com.omerfarukteam.footballteamservice.messaging.OutboxWriter;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import com.omerfarukteam.footballteamservice.repository.PlayerSpellRepository;
import com.omerfarukteam.footballteamservice.repository.TransferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Transactional
public class TransferService {

    private final PlayerService playerService;
    private final TeamService teamService;
    private final PlayerSpellRepository spellRepository;
    private final TransferRepository transferRepository;
    private final SquadRuleValidator squadRuleValidator;
    private final OutboxWriter outboxWriter;
    private final FootballMetrics metrics;
    private final PlayerMapper playerMapper;
    private final ActiveStateGuard activeStateGuard;

    @Caching(evict = {
            @CacheEvict(cacheNames = "teamPlayers", allEntries = true),
            @CacheEvict(cacheNames = "team", allEntries = true),
            @CacheEvict(cacheNames = "teams", allEntries = true)
    })
    public PlayerResponse transfer(Long playerId, TransferRequest request) {
        Player player = playerService.getEntity(playerId);
        Team toTeam = teamService.getEntity(request.toTeamId());
        Team fromTeam = player.getTeam();

        activeStateGuard.requireActive(player, "Futbolcu");

        activeStateGuard.requireMasterActive(toTeam, "Takım");
        if (toTeam.getClub() != null) {
            activeStateGuard.requireMasterActive(toTeam.getClub(), "Kulüp");
        }

        if (fromTeam != null && fromTeam.getId().equals(toTeam.getId())) {
            throw new SquadRuleViolationException("Oyuncu zaten bu takımda: " + toTeam.getName());
        }

        squadRuleValidator.validate(toTeam, player);

        LocalDate date = request.transferDate() != null ? request.transferDate() : LocalDate.now();

        spellRepository.findByPlayerIdAndEndDateIsNull(playerId)
                .ifPresent(active -> {
                    active.setEndDate(date);
                    spellRepository.saveAndFlush(active);
                });

        player.setTeam(toTeam);

        PlayerSpell newSpell = new PlayerSpell();
        newSpell.setPlayer(player);
        newSpell.setTeam(toTeam);
        newSpell.setStartDate(date);
        spellRepository.save(newSpell);

        Transfer transfer = new Transfer();
        transfer.setPlayer(player);
        transfer.setFromTeam(fromTeam);
        transfer.setToTeam(toTeam);
        transfer.setTransferDate(date);
        transfer.setFee(request.fee());
        transfer.setCurrency(request.currency());
        transfer.setType(request.type());
        transferRepository.save(transfer);

        outboxWriter.recordPlayerTransferred(new PlayerTransferredEvent(
                player.getId(),
                player.getIdentity().getFirstName(),
                player.getIdentity().getLastName(),
                player.getIdentity().getNationality(),
                player.getPosition(),
                player.getShirtNumber(),
                fromTeam != null ? fromTeam.getId() : null,
                toTeam.getId(),
                squadRuleValidator.isForeign(player, toTeam.getClub().getCountry()),
                request.type().name(),
                System.currentTimeMillis()));

        metrics.transferRecorded(request.type().name());
        return playerMapper.toResponse(player);
    }
}
