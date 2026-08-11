package com.omerfarukteam.footballteamservice.service;

import com.omerfarukteam.footballteamservice.dto.MatchAppearanceRequest;
import com.omerfarukteam.footballteamservice.dto.MatchAppearanceResponse;
import com.omerfarukteam.footballteamservice.dto.MatchRequest;
import com.omerfarukteam.footballteamservice.dto.MatchResponse;
import com.omerfarukteam.footballteamservice.dto.PageResponse;
import com.omerfarukteam.footballteamservice.entity.Match;
import com.omerfarukteam.footballteamservice.entity.MatchAppearance;
import com.omerfarukteam.footballteamservice.entity.Player;
import com.omerfarukteam.footballteamservice.entity.Team;
import com.omerfarukteam.footballteamservice.entity.vo.AttackingStats;
import com.omerfarukteam.footballteamservice.entity.vo.DefensiveStats;
import com.omerfarukteam.footballteamservice.entity.vo.DisciplineStats;
import com.omerfarukteam.footballteamservice.entity.vo.GoalkeepingStats;
import com.omerfarukteam.footballteamservice.event.MatchAppearanceRecordedEvent;
import com.omerfarukteam.footballteamservice.exception.BusinessRuleException;
import com.omerfarukteam.footballteamservice.exception.ResourceNotFoundException;
import com.omerfarukteam.footballteamservice.messaging.OutboxWriter;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import com.omerfarukteam.footballteamservice.repository.MatchAppearanceRepository;
import com.omerfarukteam.footballteamservice.repository.MatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class MatchService {

    private final MatchRepository matchRepository;
    private final MatchAppearanceRepository appearanceRepository;
    private final SeasonService seasonService;
    private final TeamService teamService;
    private final PlayerService playerService;
    private final OutboxWriter outboxWriter;
    private final FootballMetrics metrics;
    private final ActiveStateGuard activeStateGuard;

    public MatchResponse create(MatchRequest request) {
        if (request.homeTeamId().equals(request.awayTeamId())) {
            throw new BusinessRuleException("Bir takım kendisiyle maç yapamaz.");
        }
        Match match = new Match();
        match.setSeason(seasonService.getEntity(request.seasonId()));
        match.setHomeTeam(teamService.getEntity(request.homeTeamId()));
        match.setAwayTeam(teamService.getEntity(request.awayTeamId()));
        match.setMatchDate(request.matchDate());
        match.setHomeScore(request.homeScore());
        match.setAwayScore(request.awayScore());
        match.setCompetition(request.competition());
        return toResponse(matchRepository.save(match));
    }

    @Transactional(readOnly = true)
    public MatchResponse getById(Long id) {
        return toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<MatchResponse> findAll(Long seasonId, Pageable pageable) {
        return PageResponse.of(
                seasonId != null
                        ? matchRepository.findBySeasonId(seasonId, pageable)
                        : matchRepository.findAll(pageable),
                this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<MatchAppearanceResponse> getAppearances(Long matchId) {
        getEntity(matchId);
        return appearanceRepository.findByMatchIdOrderByIdAsc(matchId).stream()
                .map(this::toResponse)
                .toList();
    }

    @CacheEvict(cacheNames = "playerStats", allEntries = true)
    public MatchAppearanceResponse recordAppearance(Long matchId, MatchAppearanceRequest request) {
        Match match = getEntity(matchId);
        Player player = playerService.getEntity(request.playerId());

        activeStateGuard.requireMasterActive(player, "Futbolcu");

        Team team = request.teamId() != null
                ? teamService.getEntity(request.teamId())
                : player.getTeam();
        if (team != null) {
            activeStateGuard.requireMasterActive(team, "Takım");
        }

        if (team == null || (!team.getId().equals(match.getHomeTeam().getId())
                && !team.getId().equals(match.getAwayTeam().getId()))) {
            throw new BusinessRuleException(
                    "Oyuncunun takımı bu maçta oynamıyor (maç: " + matchId + ").");
        }

        if (appearanceRepository.existsByMatchIdAndPlayerId(matchId, player.getId())) {
            throw new BusinessRuleException(
                    "Bu oyuncunun bu maç için zaten bir performans kaydı var.");
        }

        MatchAppearance appearance = new MatchAppearance();
        appearance.setMatch(match);
        appearance.setPlayer(player);
        appearance.setTeam(team);
        appearance.setMinutesPlayed(request.minutesPlayed() != null ? request.minutesPlayed() : 0);
        appearance.setStarting(Boolean.TRUE.equals(request.starting()));
        appearance.setPosition(request.position() != null ? request.position() : player.getPosition());
        appearance.setAttacking(toAttacking(request.attacking()));
        appearance.setDefensive(toDefensive(request.defensive()));
        appearance.setGoalkeeping(toGoalkeeping(request.goalkeeping()));
        appearance.setDiscipline(toDiscipline(request.discipline()));

        MatchAppearance saved = appearanceRepository.save(appearance);

        outboxWriter.recordMatchAppearance(new MatchAppearanceRecordedEvent(
                player.getId(), match.getId(), team.getId(),
                saved.getAttacking().getGoals(), saved.getAttacking().getAssists(),
                System.currentTimeMillis()));

        metrics.goalsRecorded(saved.getAttacking().getGoals());
        return toResponse(saved);
    }

    public Match getEntity(Long id) {
        return matchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Maç bulunamadı: " + id));
    }

    private AttackingStats toAttacking(MatchAppearanceRequest.Attacking a) {
        return a == null ? new AttackingStats()
                : new AttackingStats(a.goals(), a.assists(), a.shots(), a.shotsOnTarget(), a.keyPasses());
    }

    private DefensiveStats toDefensive(MatchAppearanceRequest.Defensive d) {
        return d == null ? new DefensiveStats()
                : new DefensiveStats(d.tackles(), d.interceptions(), d.clearances(), d.blocks(), d.duelsWon());
    }

    private GoalkeepingStats toGoalkeeping(MatchAppearanceRequest.Goalkeeping g) {
        return g == null ? new GoalkeepingStats()
                : new GoalkeepingStats(g.saves(), g.goalsConceded(), g.cleanSheet(), g.punches());
    }

    private DisciplineStats toDiscipline(MatchAppearanceRequest.Discipline d) {
        return d == null ? new DisciplineStats()
                : new DisciplineStats(d.yellowCards(), d.redCards(), d.fouls());
    }

    private MatchResponse toResponse(Match m) {
        return new MatchResponse(
                m.getId(),
                m.getSeason().getId(), m.getSeason().getName(),
                m.getHomeTeam().getId(), m.getHomeTeam().getName(),
                m.getAwayTeam().getId(), m.getAwayTeam().getName(),
                m.getMatchDate(), m.getHomeScore(), m.getAwayScore(), m.getCompetition());
    }

    MatchAppearanceResponse toResponse(MatchAppearance a) {
        return new MatchAppearanceResponse(
                a.getId(),
                a.getMatch().getId(), a.getMatch().getMatchDate(),
                a.getPlayer().getId(),
                a.getTeam().getId(), a.getTeam().getName(),
                a.getMinutesPlayed(), a.isStarting(), a.getPosition(),
                a.getAttacking().getGoals(), a.getAttacking().getAssists(), a.getAttacking().getShots(),
                a.getAttacking().getShotsOnTarget(), a.getAttacking().getKeyPasses(),
                a.getDefensive().getTackles(), a.getDefensive().getInterceptions(),
                a.getDefensive().getClearances(), a.getDefensive().getBlocks(), a.getDefensive().getDuelsWon(),
                a.getGoalkeeping().getSaves(), a.getGoalkeeping().getGoalsConceded(),
                a.getGoalkeeping().isCleanSheet(), a.getGoalkeeping().getPunches(),
                a.getDiscipline().getYellowCards(), a.getDiscipline().getRedCards(), a.getDiscipline().getFouls());
    }
}
