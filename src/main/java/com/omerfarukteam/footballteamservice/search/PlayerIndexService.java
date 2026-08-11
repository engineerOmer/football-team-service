package com.omerfarukteam.footballteamservice.search;

import com.omerfarukteam.footballteamservice.dto.PageResponse;
import com.omerfarukteam.footballteamservice.entity.Player;
import com.omerfarukteam.footballteamservice.enums.Position;
import com.omerfarukteam.footballteamservice.logging.LogFields;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import com.omerfarukteam.footballteamservice.repository.MatchAppearanceRepository;
import com.omerfarukteam.footballteamservice.repository.PlayerRepository;
import com.omerfarukteam.footballteamservice.repository.PlayerSearchStats;
import com.omerfarukteam.footballteamservice.repository.PlayerStatsProjection;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Pageable;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Criteria;
import org.springframework.data.elasticsearch.core.query.CriteriaQuery;
import org.springframework.data.elasticsearch.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlayerIndexService {

    private static final Logger log = LoggerFactory.getLogger(PlayerIndexService.class);

    private final ElasticsearchOperations operations;
    private final PlayerRepository playerRepository;
    private final MatchAppearanceRepository appearanceRepository;
    private final FootballMetrics metrics;

    @Transactional(readOnly = true)
    public void reindexPlayer(Long playerId) {
        try {
            playerRepository.findById(playerId)
                    .filter(Player::isActive)
                    .map(this::toDocument)
                    .ifPresentOrElse(operations::save, () -> removePlayer(playerId));
        } catch (Exception ex) {
            warnSwallowed(FootballMetrics.OP_INDEX, ex,
                    "ES indeksleme başarısız (best-effort atlandı), playerId={}: {}",
                    playerId, ex.getMessage());
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void ensureIndexExists() {
        try {
            IndexOperations indexOps = operations.indexOps(PlayerDocument.class);
            if (!indexOps.exists()) {
                indexOps.createWithMapping();
                log.info("Elasticsearch 'players' index'i oluşturuldu (boştu).");
            }
        } catch (Exception ex) {
            warnSwallowed(FootballMetrics.OP_ENSURE_INDEX, ex,
                    "ES index'i hazırlanamadı (best-effort atlandı): {}", ex.getMessage());
        }
    }

    public void removePlayer(Long playerId) {
        try {
            operations.delete(String.valueOf(playerId), PlayerDocument.class);
        } catch (Exception ex) {
            warnSwallowed(FootballMetrics.OP_DELETE, ex,
                    "ES dokümanı silinemedi (best-effort atlandı), playerId={}: {}",
                    playerId, ex.getMessage());
        }
    }

    public PageResponse<PlayerDocument> search(String q, String nationality, Position position,
                                               Pageable pageable) {
        Criteria criteria = new Criteria();
        boolean hasFilter = false;

        if (StringUtils.hasText(q)) {
            criteria = criteria.subCriteria(
                    new Criteria("firstName").matches(q).or(new Criteria("lastName").matches(q)));
            hasFilter = true;
        }
        if (StringUtils.hasText(nationality)) {
            criteria = criteria.and(new Criteria("nationality").is(nationality));
            hasFilter = true;
        }
        if (position != null) {
            criteria = criteria.and(new Criteria("position").is(position.name()));
            hasFilter = true;
        }

        Query query = hasFilter ? new CriteriaQuery(criteria) : Query.findAll();
        query.setPageable(pageable);

        try {
            SearchHits<PlayerDocument> hits = operations.search(query, PlayerDocument.class);
            List<PlayerDocument> content = hits.stream().map(SearchHit::getContent).toList();
            return PageResponse.of(content, pageable.getPageNumber(), pageable.getPageSize(),
                    hits.getTotalHits());
        } catch (Exception ex) {
            warnSwallowed(FootballMetrics.OP_SEARCH, ex,
                    "ES araması başarısız, boş sonuç dönülüyor: {}", ex.getMessage());
            return PageResponse.of(List.of(), pageable.getPageNumber(), pageable.getPageSize(), 0);
        }
    }

    private void warnSwallowed(String operation, Exception ex, String message, Object... args) {
        metrics.searchFailure(operation);
        LogFields.with(Map.of(
                LogFields.COMPONENT, LogFields.SEARCH,
                LogFields.OPERATION, operation,
                LogFields.ERROR_TYPE, ex.getClass().getSimpleName()
        ), () -> log.warn(message, args));
    }

    @Transactional(readOnly = true)
    public long reindexAll() {

        Map<Long, PlayerSearchStats> statsByPlayer = appearanceRepository.aggregateSearchStats()
                .stream()
                .collect(Collectors.toMap(PlayerSearchStats::getPlayerId, s -> s));

        List<PlayerDocument> docs = playerRepository.findActiveWithTeamAndClub().stream()
                .map(p -> toDocument(p, statsByPlayer.get(p.getId())))
                .toList();

        IndexOperations indexOps = operations.indexOps(PlayerDocument.class);
        if (indexOps.exists()) {
            indexOps.delete();
        }

        indexOps.createWithMapping();

        if (!docs.isEmpty()) {
            operations.save(docs);
        }
        return docs.size();
    }

    private PlayerDocument toDocument(Player p) {

        PlayerStatsProjection stats = appearanceRepository.aggregateForPlayer(p.getId(), null, null);
        return toDocument(p, nz(stats.getAppearances()), nz(stats.getGoals()), nz(stats.getAssists()));
    }

    private PlayerDocument toDocument(Player p, PlayerSearchStats stats) {
        return stats == null
                ? toDocument(p, 0L, 0L, 0L)
                : toDocument(p, stats.getAppearances(), stats.getGoals(), stats.getAssists());
    }

    private PlayerDocument toDocument(Player p, long appearances, long goals, long assists) {
        String clubCountry = (p.getTeam() != null && p.getTeam().getClub() != null)
                ? p.getTeam().getClub().getCountry() : null;
        String nationality = p.getIdentity() != null ? p.getIdentity().getNationality() : null;
        boolean foreign = nationality != null && clubCountry != null
                && !nationality.equalsIgnoreCase(clubCountry);

        return new PlayerDocument(
                p.getId(),
                p.getIdentity() != null ? p.getIdentity().getFirstName() : null,
                p.getIdentity() != null ? p.getIdentity().getLastName() : null,
                nationality,
                p.getPosition() != null ? p.getPosition().name() : null,
                p.getShirtNumber(),
                p.getTeam() != null ? p.getTeam().getId() : null,
                foreign,
                appearances,
                goals,
                assists);
    }

    private static long nz(Long value) {
        return value != null ? value : 0L;
    }
}
