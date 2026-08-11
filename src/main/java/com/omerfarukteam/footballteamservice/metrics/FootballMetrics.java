package com.omerfarukteam.footballteamservice.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import com.omerfarukteam.footballteamservice.config.RabbitConfig;
import com.omerfarukteam.footballteamservice.enums.TransferType;
import com.omerfarukteam.footballteamservice.repository.MatchAppearanceRepository;
import com.omerfarukteam.footballteamservice.repository.OutboxEventRepository;
import com.omerfarukteam.footballteamservice.repository.PlayerRepository;
import com.omerfarukteam.footballteamservice.repository.TeamRepository;
import org.springframework.stereotype.Component;

@Component
public class FootballMetrics {

    public static final String OP_SEARCH = "search";
    public static final String OP_INDEX = "index";
    public static final String OP_DELETE = "delete";
    public static final String OP_ENSURE_INDEX = "ensure-index";

    public static final String RULE_MAX_PLAYERS = "max_players";
    public static final String RULE_MAX_GOALKEEPERS = "max_goalkeepers";
    public static final String RULE_MAX_FOREIGN = "max_foreign";

    private static final String SEARCH_FAILURES = "football.search.failures.total";
    private static final String DLQ_TOTAL = "football.notifications.dlq.total";
    private static final String RULE_VIOLATIONS = "football.squad.rule.violations.total";
    private static final String TRANSFERS = "football.transfers.total";

    private final MeterRegistry registry;
    private final Counter playersAdded;
    private final Counter outboxPublished;
    private final Counter outboxFailures;
    private final Counter goalsRecorded;
    private final Counter playersDeleted;
    private final Counter playersDeactivated;
    private final Counter playersReactivated;

    public FootballMetrics(MeterRegistry registry,
                           TeamRepository teamRepository,
                           PlayerRepository playerRepository,
                           OutboxEventRepository outboxRepository,
                           MatchAppearanceRepository appearanceRepository) {
        this.registry = registry;
        this.playersAdded = Counter.builder("football.players.added.total")
                .description("Toplam eklenen oyuncu sayisi")
                .register(registry);
        this.outboxPublished = Counter.builder("football.outbox.published.total")
                .description("Outbox relay tarafindan Kafka'ya basilan event sayisi")
                .register(registry);
        this.outboxFailures = Counter.builder("football.outbox.failures.total")
                .description("Outbox relay'in Kafka'ya basamadigi tick sayisi")
                .register(registry);
        this.goalsRecorded = Counter.builder("football.goals.recorded.total")
                .description("Bu surec ayaga kalktigindan beri API'den kaydedilen gol")
                .register(registry);
        this.playersDeleted = Counter.builder("football.players.deleted.total")
                .description("Kalici olarak silinen oyuncu sayisi")
                .register(registry);
        this.playersDeactivated = Counter.builder("football.players.deactivated.total")
                .description("Soft delete ile pasife cekilen oyuncu sayisi")
                .register(registry);
        this.playersReactivated = Counter.builder("football.players.reactivated.total")
                .description("Tekrar aktife alinan oyuncu sayisi")
                .register(registry);

        Gauge.builder("football.teams.active", teamRepository, r -> (double) r.countByActiveTrue())
                .description("Aktif takim sayisi")
                .register(registry);
        Gauge.builder("football.players.active", playerRepository, r -> (double) r.countByActiveTrue())
                .description("Aktif oyuncu sayisi")
                .register(registry);
        Gauge.builder("football.outbox.pending", outboxRepository, r -> (double) r.countByPublishedFalse())
                .description("Kafka'ya basilmayi bekleyen outbox kaydi (0'dan uzaklasirsa relay geride)")
                .register(registry);

        Gauge.builder("football.goals", appearanceRepository, r -> (double) r.sumAllGoals())
                .description("Veritabanindaki toplam gol (MatchAppearance'lardan SUM ile turetilir)")
                .register(registry);

        for (String operation : new String[]{OP_SEARCH, OP_INDEX, OP_DELETE, OP_ENSURE_INDEX}) {
            searchFailureCounter(operation);
        }
        for (String queue : new String[]{RabbitConfig.PLAYER_ADDED_QUEUE,
                RabbitConfig.PLAYER_TRANSFERRED_QUEUE}) {
            dlqCounter(queue);
        }
        for (String rule : new String[]{RULE_MAX_PLAYERS, RULE_MAX_GOALKEEPERS, RULE_MAX_FOREIGN}) {
            ruleViolationCounter(rule);
        }
        for (TransferType type : TransferType.values()) {
            transferCounter(type.name());
        }
    }

    public void playerAdded() {
        playersAdded.increment();
    }

    public void playerDeleted(int count) {
        if (count > 0) {
            playersDeleted.increment(count);
        }
    }

    public void playerDeactivated(int count) {
        if (count > 0) {
            playersDeactivated.increment(count);
        }
    }

    public void playerReactivated(int count) {
        if (count > 0) {
            playersReactivated.increment(count);
        }
    }

    public void ruleViolation(String rule) {
        ruleViolationCounter(rule).increment();
    }

    public void transferRecorded(String type) {
        transferCounter(type).increment();
    }

    public void outboxPublished(int count) {
        if (count > 0) {
            outboxPublished.increment(count);
        }
    }

    public void outboxFailure() {
        outboxFailures.increment();
    }

    public void searchFailure(String operation) {
        searchFailureCounter(operation).increment();
    }

    public void notificationDeadLettered(String queue) {
        dlqCounter(queue).increment();
    }

    private Counter searchFailureCounter(String operation) {
        return Counter.builder(SEARCH_FAILURES)
                .description("Yutulan Elasticsearch hatalari (best-effort akista sessiz kalmasin)")
                .tag("operation", operation)
                .register(registry);
    }

    private Counter dlqCounter(String queue) {
        return Counter.builder(DLQ_TOTAL)
                .description("Retry tukendikten sonra DLQ'ya dusen bildirim sayisi")
                .tag("queue", queue)
                .register(registry);
    }

    private Counter ruleViolationCounter(String rule) {
        return Counter.builder(RULE_VIOLATIONS)
                .description("Kadro kurali ihlali nedeniyle reddedilen istek (409)")
                .tag("rule", rule)
                .register(registry);
    }

    private Counter transferCounter(String type) {
        return Counter.builder(TRANSFERS)
                .description("Kaydedilen transfer sayisi")
                .tag("type", type)
                .register(registry);
    }

    public void goalsRecorded(int goals) {
        if (goals > 0) {
            goalsRecorded.increment(goals);
        }
    }
}
