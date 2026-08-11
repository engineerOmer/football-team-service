package com.omerfarukteam.footballteamservice.service;

import com.omerfarukteam.footballteamservice.dto.PageResponse;
import com.omerfarukteam.footballteamservice.dto.PlayerResponse;
import com.omerfarukteam.footballteamservice.dto.TeamRequest;
import com.omerfarukteam.footballteamservice.dto.TeamResponse;
import com.omerfarukteam.footballteamservice.entity.Club;
import com.omerfarukteam.footballteamservice.entity.Player;
import com.omerfarukteam.footballteamservice.entity.Team;
import com.omerfarukteam.footballteamservice.event.PlayerDeactivatedEvent;
import com.omerfarukteam.footballteamservice.messaging.OutboxWriter;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import com.omerfarukteam.footballteamservice.exception.InactiveEntityException;
import com.omerfarukteam.footballteamservice.exception.ResourceNotFoundException;
import com.omerfarukteam.footballteamservice.mapper.PlayerMapper;
import com.omerfarukteam.footballteamservice.mapper.TeamMapper;
import com.omerfarukteam.footballteamservice.repository.PlayerRepository;
import com.omerfarukteam.footballteamservice.repository.TeamPlayerCount;
import com.omerfarukteam.footballteamservice.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class TeamService {

    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final ClubService clubService;
    private final TeamMapper teamMapper;
    private final PlayerMapper playerMapper;
    private final OutboxWriter outboxWriter;
    private final FootballMetrics metrics;
    private final ActiveStateGuard activeStateGuard;

    @Cacheable(cacheNames = "teams",
            key = "#pageable.pageNumber + '-' + #pageable.pageSize + '-' + #pageable.sort")
    @Transactional(readOnly = true)
    public PageResponse<TeamResponse> findAll(Pageable pageable) {
        Page<Team> page = teamRepository.findByActiveTrue(pageable);

        Map<Long, Long> counts = activePlayerCounts(page.getContent());
        return PageResponse.of(page,
                team -> teamMapper.toResponse(team, intCount(counts.get(team.getId()))));
    }

    @Cacheable(cacheNames = "team", key = "#id")
    @Transactional(readOnly = true)
    public TeamResponse getById(Long id) {
        return toResponseWithCount(getEntity(id));
    }

    @CacheEvict(cacheNames = "teams", allEntries = true)
    public TeamResponse create(TeamRequest request) {
        Club club = clubService.getEntity(request.clubId());
        activeStateGuard.requireMasterActive(club, "Kulüp");
        Team team = new Team();
        team.setName(request.name());
        team.setCategory(request.category());
        team.setClub(club);
        return toResponseWithCount(teamRepository.save(team));
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = "teams", allEntries = true),
            @CacheEvict(cacheNames = "team", key = "#id"),
            @CacheEvict(cacheNames = "teamPlayers", key = "#id")
    })
    public TeamResponse update(Long id, TeamRequest request) {
        Team team = getEntity(id);
        activeStateGuard.requireActive(team, "Takım");
        if (team.getClub() != null) {
            activeStateGuard.requireMasterActive(team.getClub(), "Kulüp");
        }
        team.setName(request.name());
        team.setCategory(request.category());
        if (team.getClub() == null || !team.getClub().getId().equals(request.clubId())) {
            Club newClub = clubService.getEntity(request.clubId());
            activeStateGuard.requireMasterActive(newClub, "Kulüp");
            team.setClub(newClub);
        }
        return toResponseWithCount(teamRepository.save(team));
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = "teams", allEntries = true),
            @CacheEvict(cacheNames = "team", key = "#id"),
            @CacheEvict(cacheNames = "teamPlayers", key = "#id")
    })
    public void delete(Long id) {
        Team team = getEntity(id);
        activeStateGuard.requireActive(team, "Takım");

        long now = System.currentTimeMillis();
        List<Long> deactivatedPlayerIds = new ArrayList<>();
        for (Player player : team.getPlayers()) {
            if (player.isActive()) {
                player.deactivate();
                deactivatedPlayerIds.add(player.getId());
            }
        }
        team.deactivate();
        teamRepository.save(team);

        deactivatedPlayerIds.forEach(playerId ->
                outboxWriter.recordPlayerDeactivated(new PlayerDeactivatedEvent(playerId, id, now)));
        metrics.playerDeactivated(deactivatedPlayerIds.size());
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = "teams", allEntries = true),
            @CacheEvict(cacheNames = "team", key = "#id"),
            @CacheEvict(cacheNames = "teamPlayers", key = "#id")
    })
    public TeamResponse reactivate(Long id) {
        Team team = getEntity(id);
        if (team.isActive()) {
            throw new InactiveEntityException("Takım #" + id + " zaten aktif.");
        }
        if (team.getClub() != null) {
            activeStateGuard.requireMasterActive(team.getClub(), "Kulüp");
        }
        team.reactivate();
        return toResponseWithCount(teamRepository.save(team));
    }

    @Cacheable(cacheNames = "teamPlayers", key = "#teamId")
    @Transactional(readOnly = true)
    public List<PlayerResponse> getPlayers(Long teamId) {
        getEntity(teamId);
        return playerRepository.findByTeamIdAndActiveTrue(teamId).stream()
                .map(playerMapper::toResponse)
                .toList();
    }

    public Team getEntity(Long id) {
        return teamRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Takım bulunamadı: " + id));
    }

    private TeamResponse toResponseWithCount(Team team) {
        return teamMapper.toResponse(team,
                (int) playerRepository.countByTeamIdAndActiveTrue(team.getId()));
    }

    private Map<Long, Long> activePlayerCounts(Collection<Team> teams) {
        List<Long> teamIds = teams.stream().map(Team::getId).toList();
        if (teamIds.isEmpty()) {
            return Map.of();
        }
        return playerRepository.countActiveByTeamIds(teamIds).stream()
                .collect(Collectors.toMap(TeamPlayerCount::getTeamId, TeamPlayerCount::getPlayerCount));
    }

    private int intCount(Long count) {
        return count == null ? 0 : count.intValue();
    }
}
