package com.omerfarukteam.footballteamservice.service;

import com.omerfarukteam.footballteamservice.dto.MatchAppearanceResponse;
import com.omerfarukteam.footballteamservice.dto.PageResponse;
import com.omerfarukteam.footballteamservice.dto.PlayerStatsResponse;
import com.omerfarukteam.footballteamservice.dto.TopScorerResponse;
import com.omerfarukteam.footballteamservice.repository.MatchAppearanceRepository;
import com.omerfarukteam.footballteamservice.repository.PlayerStatsProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlayerStatsService {

    private final MatchAppearanceRepository appearanceRepository;
    private final PlayerService playerService;
    private final MatchService matchService;

    @Cacheable(cacheNames = "playerStats", key = "#playerId + '-' + #seasonId + '-' + #teamId")
    public PlayerStatsResponse getPlayerStats(Long playerId, Long seasonId, Long teamId) {
        playerService.getEntity(playerId);
        PlayerStatsProjection p = appearanceRepository.aggregateForPlayer(playerId, seasonId, teamId);
        return new PlayerStatsResponse(
                playerId, seasonId, teamId,
                nz(p.getAppearances()), nz(p.getMinutes()),
                nz(p.getGoals()), nz(p.getAssists()), nz(p.getShots()), nz(p.getShotsOnTarget()),
                nz(p.getKeyPasses()),
                nz(p.getTackles()), nz(p.getInterceptions()), nz(p.getClearances()),
                nz(p.getBlocks()), nz(p.getDuelsWon()),
                nz(p.getSaves()), nz(p.getGoalsConceded()), nz(p.getCleanSheets()), nz(p.getPunches()),
                nz(p.getYellowCards()), nz(p.getRedCards()), nz(p.getFouls()));
    }

    public PageResponse<MatchAppearanceResponse> getAppearances(Long playerId, Pageable pageable) {
        playerService.getEntity(playerId);
        return PageResponse.of(appearanceRepository.findByPlayerId(playerId, pageable),
                matchService::toResponse);
    }

    public List<TopScorerResponse> getTopScorers(Long teamId, Long seasonId) {
        return appearanceRepository.topScorers(teamId, seasonId).stream()
                .map(t -> new TopScorerResponse(t.getPlayerId(), t.getFirstName(), t.getLastName(),
                        nz(t.getGoals()), nz(t.getAssists())))
                .toList();
    }

    private static long nz(Long value) {
        return value != null ? value : 0L;
    }
}
