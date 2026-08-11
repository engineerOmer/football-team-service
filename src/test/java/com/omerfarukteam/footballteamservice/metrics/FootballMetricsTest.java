package com.omerfarukteam.footballteamservice.metrics;

import com.omerfarukteam.footballteamservice.config.RabbitConfig;
import com.omerfarukteam.footballteamservice.enums.TransferType;
import com.omerfarukteam.footballteamservice.repository.MatchAppearanceRepository;
import com.omerfarukteam.footballteamservice.repository.OutboxEventRepository;
import com.omerfarukteam.footballteamservice.repository.PlayerRepository;
import com.omerfarukteam.footballteamservice.repository.TeamRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("FootballMetrics - arama hatasi ve DLQ sayaclari")
class FootballMetricsTest {

    @Mock
    private TeamRepository teamRepository;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private OutboxEventRepository outboxRepository;
    @Mock
    private MatchAppearanceRepository appearanceRepository;

    private MeterRegistry registry;
    private FootballMetrics metrics;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        metrics = new FootballMetrics(registry, teamRepository, playerRepository,
                outboxRepository, appearanceRepository);
    }

    @Test
    @DisplayName("Yutulan ES hatasi operation etiketiyle sayilir")
    void countsSwallowedSearchFailure() {
        metrics.searchFailure(FootballMetrics.OP_SEARCH);
        metrics.searchFailure(FootballMetrics.OP_SEARCH);
        metrics.searchFailure(FootballMetrics.OP_INDEX);

        assertThat(counter("football.search.failures.total", "operation", "search")).isEqualTo(2.0);
        assertThat(counter("football.search.failures.total", "operation", "index")).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Hic hata yokken sayac 0 olarak KAYITLI (panel 'No data' degil 0 gostersin)")
    void preRegistersCountersAtZero() {
        assertThat(counter("football.search.failures.total", "operation", "search")).isZero();
        assertThat(counter("football.search.failures.total", "operation", "delete")).isZero();
        assertThat(counter("football.search.failures.total", "operation", "ensure-index")).isZero();
        assertThat(counter("football.notifications.dlq.total", "queue", RabbitConfig.PLAYER_ADDED_QUEUE))
                .isZero();
    }

    @Test
    @DisplayName("Gol / kural ihlali / transfer sayaclari da acilista 0 olarak KAYITLI")
    void preRegistersDomainCountersAtZero() {

        assertThat(registry.get("football.goals.recorded.total").counter().count()).isZero();
        assertThat(registry.get("football.players.deleted.total").counter().count()).isZero();
        assertThat(registry.get("football.players.deactivated.total").counter().count()).isZero();
        assertThat(registry.get("football.players.reactivated.total").counter().count()).isZero();

        assertThat(counter("football.squad.rule.violations.total", "rule",
                FootballMetrics.RULE_MAX_PLAYERS)).isZero();
        assertThat(counter("football.squad.rule.violations.total", "rule",
                FootballMetrics.RULE_MAX_GOALKEEPERS)).isZero();
        assertThat(counter("football.squad.rule.violations.total", "rule",
                FootballMetrics.RULE_MAX_FOREIGN)).isZero();

        for (TransferType type : TransferType.values()) {
            assertThat(counter("football.transfers.total", "type", type.name()))
                    .as("transfer tipi %s", type)
                    .isZero();
        }
    }

    @Test
    @DisplayName("Toplam gol gauge'i DB'den okunur (sayacin aksine restart'ta sifirlanmaz)")
    void readsTotalGoalsFromDatabase() {

        org.mockito.Mockito.when(appearanceRepository.sumAllGoals()).thenReturn(35L);

        assertThat(registry.get("football.goals").gauge().value()).isEqualTo(35.0);
        assertThat(registry.get("football.goals.recorded.total").counter().count()).isZero();
    }

    @Test
    @DisplayName("Gol sayaci yalnizca gol varken artar")
    void countsRecordedGoals() {
        metrics.goalsRecorded(2);
        metrics.goalsRecorded(0);
        metrics.goalsRecorded(1);

        assertThat(registry.get("football.goals.recorded.total").counter().count()).isEqualTo(3.0);
    }

    @Test
    @DisplayName("DLQ'ya dusen mesaj kuyruk etiketiyle sayilir")
    void countsDeadLetteredNotification() {
        metrics.notificationDeadLettered(RabbitConfig.PLAYER_ADDED_QUEUE);

        assertThat(counter("football.notifications.dlq.total", "queue", RabbitConfig.PLAYER_ADDED_QUEUE))
                .isEqualTo(1.0);
        assertThat(counter("football.notifications.dlq.total", "queue",
                RabbitConfig.PLAYER_TRANSFERRED_QUEUE)).isZero();
    }

    private double counter(String name, String tagKey, String tagValue) {
        return registry.get(name).tag(tagKey, tagValue).counter().count();
    }
}
