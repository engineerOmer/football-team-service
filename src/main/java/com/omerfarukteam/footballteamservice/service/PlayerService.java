package com.omerfarukteam.footballteamservice.service;

import com.omerfarukteam.footballteamservice.dto.PlayerRequest;
import com.omerfarukteam.footballteamservice.dto.PlayerResponse;
import com.omerfarukteam.footballteamservice.dto.PlayerSpellResponse;
import com.omerfarukteam.footballteamservice.entity.Player;
import com.omerfarukteam.footballteamservice.entity.PlayerSpell;
import com.omerfarukteam.footballteamservice.entity.Team;
import com.omerfarukteam.footballteamservice.event.PlayerAddedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerDeactivatedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerReactivatedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerUpdatedEvent;
import com.omerfarukteam.footballteamservice.exception.InactiveEntityException;
import com.omerfarukteam.footballteamservice.exception.ResourceNotFoundException;
import com.omerfarukteam.footballteamservice.mapper.PlayerMapper;
import com.omerfarukteam.footballteamservice.messaging.OutboxWriter;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import com.omerfarukteam.footballteamservice.repository.PlayerRepository;
import com.omerfarukteam.footballteamservice.repository.PlayerSpellRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class PlayerService {

    private final PlayerRepository playerRepository;
    private final PlayerSpellRepository playerSpellRepository;
    private final TeamService teamService;
    private final PlayerMapper playerMapper;
    private final OutboxWriter outboxWriter;
    private final FootballMetrics metrics;
    private final SquadRuleValidator squadRuleValidator;
    private final ActiveStateGuard activeStateGuard;

    @Caching(evict = {
            @CacheEvict(cacheNames = "teamPlayers", key = "#teamId"),
            @CacheEvict(cacheNames = "team", key = "#teamId"),
            @CacheEvict(cacheNames = "teams", allEntries = true)
    })
    public PlayerResponse addToTeam(Long teamId, PlayerRequest request) {
        Team team = teamService.getEntity(teamId);

        activeStateGuard.requireMasterActive(team, "Takım");
        if (team.getClub() != null) {
            activeStateGuard.requireMasterActive(team.getClub(), "Kulüp");
        }

        Player player = playerMapper.toEntity(request);

        squadRuleValidator.validate(team, player);

        team.addPlayer(player);
        Player saved = playerRepository.save(player);

        openSpell(saved, team, LocalDate.now());

        outboxWriter.recordPlayerAdded(new PlayerAddedEvent(
                saved.getId(),
                saved.getIdentity().getFirstName(),
                saved.getIdentity().getLastName(),
                saved.getIdentity().getNationality(),
                saved.getPosition(),
                saved.getShirtNumber(),
                team.getId(),
                squadRuleValidator.isForeign(saved, team.getClub().getCountry()),
                System.currentTimeMillis()));

        metrics.playerAdded();
        return playerMapper.toResponse(saved);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = "teamPlayers", allEntries = true),
            @CacheEvict(cacheNames = "team", allEntries = true),
            @CacheEvict(cacheNames = "teams", allEntries = true)
    })
    public PlayerResponse update(Long playerId, PlayerRequest request) {
        Player player = getEntity(playerId);
        activeStateGuard.requireActive(player, "Futbolcu");

        Team team = player.getTeam();
        if (team != null) {
            activeStateGuard.requireMasterActive(team, "Takım");
            if (team.getClub() != null) {
                activeStateGuard.requireMasterActive(team.getClub(), "Kulüp");
            }

            squadRuleValidator.validateUpdate(team, player, request.position(), request.nationality());
        }

        playerMapper.updateEntity(player, request);

        if (request.addresses() != null) {
            player.replaceAddresses(request.addresses().stream().map(playerMapper::toAddress).toList());
        }

        Player saved = playerRepository.save(player);

        outboxWriter.recordPlayerUpdated(new PlayerUpdatedEvent(
                saved.getId(),
                team != null ? team.getId() : null,
                System.currentTimeMillis()));

        return playerMapper.toResponse(saved);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = "teamPlayers", allEntries = true),
            @CacheEvict(cacheNames = "team", allEntries = true),
            @CacheEvict(cacheNames = "teams", allEntries = true)
    })
    public void deactivate(Long playerId) {
        Player player = getEntity(playerId);
        activeStateGuard.requireActive(player, "Futbolcu");

        Long teamId = player.getTeam() != null ? player.getTeam().getId() : null;
        player.deactivate();
        playerRepository.save(player);

        outboxWriter.recordPlayerDeactivated(
                new PlayerDeactivatedEvent(playerId, teamId, System.currentTimeMillis()));
        metrics.playerDeactivated(1);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = "teamPlayers", allEntries = true),
            @CacheEvict(cacheNames = "team", allEntries = true),
            @CacheEvict(cacheNames = "teams", allEntries = true)
    })
    public PlayerResponse reactivate(Long playerId) {
        Player player = getEntity(playerId);
        if (player.isActive()) {
            throw new InactiveEntityException("Futbolcu #" + playerId + " zaten aktif.");
        }

        Team team = player.getTeam();
        if (team != null) {
            activeStateGuard.requireMasterActive(team, "Takım");
            if (team.getClub() != null) {
                activeStateGuard.requireMasterActive(team.getClub(), "Kulüp");
            }
        }

        player.reactivate();
        playerRepository.save(player);

        outboxWriter.recordPlayerReactivated(new PlayerReactivatedEvent(
                playerId, team != null ? team.getId() : null, System.currentTimeMillis()));
        metrics.playerReactivated(1);
        return playerMapper.toResponse(player);
    }

    @Transactional(readOnly = true)
    public PlayerResponse getById(Long id) {
        return playerMapper.toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<PlayerSpellResponse> getHistory(Long playerId) {
        getEntity(playerId);
        return playerSpellRepository.findByPlayerIdOrderByStartDateAscIdAsc(playerId).stream()
                .map(this::toSpellResponse)
                .toList();
    }

    PlayerSpell openSpell(Player player, Team team, LocalDate startDate) {
        PlayerSpell spell = new PlayerSpell();
        spell.setPlayer(player);
        spell.setTeam(team);
        spell.setStartDate(startDate);
        return playerSpellRepository.save(spell);
    }

    Player getEntity(Long id) {
        return playerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Futbolcu bulunamadı: " + id));
    }

    private PlayerSpellResponse toSpellResponse(PlayerSpell spell) {
        Team team = spell.getTeam();
        return new PlayerSpellResponse(
                team.getId(),
                team.getName(),
                team.getClub() != null ? team.getClub().getName() : null,
                spell.getStartDate(),
                spell.getEndDate(),
                spell.isActive());
    }
}
