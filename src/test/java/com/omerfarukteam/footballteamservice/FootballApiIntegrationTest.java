package com.omerfarukteam.footballteamservice;

import com.omerfarukteam.footballteamservice.dto.AddressDto;
import com.omerfarukteam.footballteamservice.dto.ClubRequest;
import com.omerfarukteam.footballteamservice.dto.ClubResponse;
import com.omerfarukteam.footballteamservice.dto.MatchAppearanceRequest;
import com.omerfarukteam.footballteamservice.dto.MatchAppearanceResponse;
import com.omerfarukteam.footballteamservice.dto.MatchRequest;
import com.omerfarukteam.footballteamservice.dto.MatchResponse;
import com.omerfarukteam.footballteamservice.dto.PlayerRequest;
import com.omerfarukteam.footballteamservice.dto.PlayerResponse;
import com.omerfarukteam.footballteamservice.dto.PlayerSpellResponse;
import com.omerfarukteam.footballteamservice.dto.PlayerStatsResponse;
import com.omerfarukteam.footballteamservice.dto.SeasonRequest;
import com.omerfarukteam.footballteamservice.dto.SeasonResponse;
import com.omerfarukteam.footballteamservice.dto.TeamRequest;
import com.omerfarukteam.footballteamservice.dto.TeamResponse;
import com.omerfarukteam.footballteamservice.dto.TopScorerResponse;
import com.omerfarukteam.footballteamservice.dto.TransferRequest;
import com.omerfarukteam.footballteamservice.enums.AddressType;
import com.omerfarukteam.footballteamservice.enums.Position;
import com.omerfarukteam.footballteamservice.enums.TeamCategory;
import com.omerfarukteam.footballteamservice.enums.TransferType;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {

                "app.outbox.relay.enabled=false",
                "spring.kafka.listener.auto-startup=false",
                "spring.kafka.properties.request.timeout.ms=2000",
                "spring.kafka.properties.default.api.timeout.ms=2000",

                "spring.jpa.properties.hibernate.generate_statistics=true"
        })
@Import(FootballApiIntegrationTest.PostgresConfig.class)
@DisplayName("API entegrasyon - gerçek Postgres ile uçtan uca")
class FootballApiIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class PostgresConfig {
        @Bean
        @ServiceConnection
        @SuppressWarnings("rawtypes")
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer(DockerImageName.parse("postgres:latest"));
        }

        @Bean
        @ServiceConnection(name = "redis")
        GenericContainer<?> redis() {
            return new GenericContainer<>(DockerImageName.parse("redis:latest")).withExposedPorts(6379);
        }

        @Bean
        @ServiceConnection
        @SuppressWarnings("rawtypes")
        RabbitMQContainer rabbitmq() {
            return new RabbitMQContainer(DockerImageName.parse("rabbitmq:latest"));
        }
    }

    @Autowired
    private Environment env;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private RestClient client;

    @BeforeEach
    void setUp() {
        client = RestClient.create("http://localhost:" + env.getProperty("local.server.port"));
    }

    @Test
    @DisplayName("Kulüp -> takım -> oyuncu akışı ve 2 kaleci kuralı (409)")
    void fullFlowAndGoalkeeperRule() {

        ResponseEntity<ClubResponse> club = post(
                "/api/clubs", new ClubRequest("Galatasaray", 1905, "TR", "Istanbul"), ClubResponse.class);
        assertThat(club.getStatusCode().value()).isEqualTo(201);
        Long clubId = club.getBody().id();
        assertThat(clubId).isNotNull();

        ResponseEntity<TeamResponse> team = post(
                "/api/teams", new TeamRequest("A Takimi", TeamCategory.SENIOR, clubId), TeamResponse.class);
        assertThat(team.getStatusCode().value()).isEqualTo(201);
        Long teamId = team.getBody().id();

        assertThat(addPlayer(teamId, "Fernando", "Muslera", "UY", Position.GOALKEEPER, 1)
                .getStatusCode().value()).isEqualTo(201);
        assertThat(addPlayer(teamId, "Gunay", "Guvenc", "TR", Position.GOALKEEPER, 12)
                .getStatusCode().value()).isEqualTo(201);

        ResponseEntity<String> third = post("/api/teams/" + teamId + "/players",
                new PlayerRequest("Ucuncu", "Kaleci", null, null, "TR", Position.GOALKEEPER, 25, null),
                String.class);
        assertThat(third.getStatusCode().value()).isEqualTo(409);
        assertThat(third.getBody()).contains("kaleci");

        ResponseEntity<PlayerResponse> foreign = addPlayer(teamId, "Mauro", "Icardi", "AR", Position.FORWARD, 9);
        assertThat(foreign.getStatusCode().value()).isEqualTo(201);
        assertThat(foreign.getBody().foreign()).isTrue();

        ResponseEntity<PlayerResponse[]> players = get(
                "/api/teams/" + teamId + "/players", PlayerResponse[].class);
        assertThat(players.getStatusCode().value()).isEqualTo(200);
        assertThat(players.getBody()).hasSize(3);

        ResponseEntity<PlayerResponse[]> cached = get(
                "/api/teams/" + teamId + "/players", PlayerResponse[].class);
        assertThat(cached.getStatusCode().value()).isEqualTo(200);
        assertThat(cached.getBody()).hasSize(3);
        assertThat(cached.getBody()[0].firstName()).isEqualTo(players.getBody()[0].firstName());

        assertThat(get("/api/teams", TeamPage.class).getBody().content()).isNotEmpty();
        assertThat(get("/api/teams", TeamPage.class).getBody().content()).isNotEmpty();

        TeamPage teams = get("/api/teams?size=100", TeamPage.class).getBody();
        assertThat(teams.content()).extracting(TeamResponse::id).contains(teamId);
        assertThat(teams.totalElements()).isPositive();

        TeamPage firstPage = get("/api/teams?page=0&size=1", TeamPage.class).getBody();
        assertThat(firstPage.content()).hasSize(1);
        assertThat(firstPage.size()).isEqualTo(1);
    }

    record TeamPage(List<TeamResponse> content, int page, int size, long totalElements,
                    int totalPages, boolean last) {
    }

    record AppearancePage(List<MatchAppearanceResponse> content, long totalElements) {
    }

    @Test
    @DisplayName("Transfer: geçmiş korunur (eski dönem kapanır, yeni dönem açılır)")
    void transferKeepsHistory() {
        ClubResponse club = post("/api/clubs",
                new ClubRequest("Transfer FC", 1950, "TR", "Izmir"), ClubResponse.class).getBody();

        Long teamA = post("/api/teams", new TeamRequest("A Takimi", TeamCategory.SENIOR, club.id()),
                TeamResponse.class).getBody().id();
        Long teamB = post("/api/teams", new TeamRequest("B Takimi", TeamCategory.SENIOR, club.id()),
                TeamResponse.class).getBody().id();

        Long playerId = addPlayer(teamA, "Arda", "Guler", "TR", Position.MIDFIELDER, 10).getBody().id();

        PlayerSpellResponse[] before = get("/api/players/" + playerId + "/history",
                PlayerSpellResponse[].class).getBody();
        assertThat(before).hasSize(1);
        assertThat(before[0].teamId()).isEqualTo(teamA);
        assertThat(before[0].active()).isTrue();

        ResponseEntity<PlayerResponse> transferred = post("/api/players/" + playerId + "/transfer",
                new TransferRequest(teamB, TransferType.PERMANENT, LocalDate.now(),
                        new BigDecimal("1000000.00"), "EUR"),
                PlayerResponse.class);
        assertThat(transferred.getStatusCode().value()).isEqualTo(200);
        assertThat(transferred.getBody().teamId()).isEqualTo(teamB);

        PlayerSpellResponse[] after = get("/api/players/" + playerId + "/history",
                PlayerSpellResponse[].class).getBody();
        assertThat(after).hasSize(2);
        assertThat(after[0].teamId()).isEqualTo(teamA);
        assertThat(after[0].active()).isFalse();
        assertThat(after[0].endDate()).isNotNull();
        assertThat(after[1].teamId()).isEqualTo(teamB);
        assertThat(after[1].active()).isTrue();

        assertThat(get("/api/teams/" + teamB + "/players", PlayerResponse[].class).getBody()).hasSize(1);
        assertThat(get("/api/teams/" + teamA + "/players", PlayerResponse[].class).getBody()).isEmpty();
    }

    @Test
    @DisplayName("Soft delete: oyuncu pasife çekilince listeden düşer, reactivate ile geri gelir; pasif takıma ekleme 409")
    void softDeleteAndReactivateFlow() {
        ClubResponse club = post("/api/clubs",
                new ClubRequest("Soft FC", 1970, "TR", "Ankara"), ClubResponse.class).getBody();
        Long teamId = post("/api/teams", new TeamRequest("SD Takimi", TeamCategory.SENIOR, club.id()),
                TeamResponse.class).getBody().id();
        Long playerId = addPlayer(teamId, "Hakan", "Calhanoglu", "TR", Position.MIDFIELDER, 10)
                .getBody().id();

        assertThat(get("/api/teams/" + teamId + "/players", PlayerResponse[].class).getBody()).hasSize(1);

        assertThat(delete("/api/players/" + playerId).getStatusCode().value()).isEqualTo(204);
        assertThat(get("/api/teams/" + teamId + "/players", PlayerResponse[].class).getBody()).isEmpty();

        ResponseEntity<PlayerResponse> reactivated =
                postNoBody("/api/players/" + playerId + "/reactivate", PlayerResponse.class);
        assertThat(reactivated.getStatusCode().value()).isEqualTo(200);
        assertThat(reactivated.getBody().active()).isTrue();
        assertThat(get("/api/teams/" + teamId + "/players", PlayerResponse[].class).getBody()).hasSize(1);

        assertThat(delete("/api/teams/" + teamId).getStatusCode().value()).isEqualTo(204);
        assertThat(get("/api/teams?size=100", TeamPage.class).getBody().content())
                .extracting(TeamResponse::id).doesNotContain(teamId);

        ResponseEntity<String> blocked = post("/api/teams/" + teamId + "/players",
                new PlayerRequest("Yeni", "Oyuncu", null, null, "TR", Position.DEFENDER, 5, null),
                String.class);
        assertThat(blocked.getStatusCode().value()).isEqualTo(409);
    }

    @Test
    @DisplayName("Maç istatistiği: kaydedilir, toplamlar türetilir, mükerrer kayıt 409")
    void recordsMatchStatsAndAggregates() {
        ClubResponse club = post("/api/clubs",
                new ClubRequest("Stat FC", 1960, "TR", "Bursa"), ClubResponse.class).getBody();
        Long home = post("/api/teams", new TeamRequest("Ev Sahibi", TeamCategory.SENIOR, club.id()),
                TeamResponse.class).getBody().id();
        Long away = post("/api/teams", new TeamRequest("Deplasman", TeamCategory.SENIOR, club.id()),
                TeamResponse.class).getBody().id();
        Long playerId = addPlayer(home, "Burak", "Yilmaz", "TR", Position.FORWARD, 17).getBody().id();

        Long seasonId = post("/api/seasons",
                new SeasonRequest("2025/26", LocalDate.of(2025, 8, 1), LocalDate.of(2026, 5, 31)),
                SeasonResponse.class).getBody().id();

        Long matchId = post("/api/matches",
                new MatchRequest(seasonId, home, away, LocalDate.of(2025, 9, 14), 3, 1, "Super Lig"),
                MatchResponse.class).getBody().id();

        ResponseEntity<MatchAppearanceResponse> appearance = post("/api/matches/" + matchId + "/appearances",
                new MatchAppearanceRequest(playerId, null, 90, true, Position.FORWARD,
                        new MatchAppearanceRequest.Attacking(2, 1, 5, 3, 4),
                        new MatchAppearanceRequest.Defensive(1, 0, 0, 0, 6),
                        null,
                        new MatchAppearanceRequest.Discipline(1, 0, 2)),
                MatchAppearanceResponse.class);
        assertThat(appearance.getStatusCode().value()).isEqualTo(201);
        assertThat(appearance.getBody().goals()).isEqualTo(2);
        assertThat(appearance.getBody().teamId()).isEqualTo(home);

        PlayerStatsResponse stats = get("/api/players/" + playerId + "/stats",
                PlayerStatsResponse.class).getBody();
        assertThat(stats.appearances()).isEqualTo(1);
        assertThat(stats.goals()).isEqualTo(2);
        assertThat(stats.assists()).isEqualTo(1);
        assertThat(stats.shots()).isEqualTo(5);
        assertThat(stats.shotsOnTarget()).isEqualTo(3);
        assertThat(stats.minutesPlayed()).isEqualTo(90);
        assertThat(stats.yellowCards()).isEqualTo(1);
        assertThat(stats.saves()).isZero();

        assertThat(get("/api/players/" + playerId + "/stats?seasonId=" + seasonId,
                PlayerStatsResponse.class).getBody().goals()).isEqualTo(2);

        ResponseEntity<String> duplicate = post("/api/matches/" + matchId + "/appearances",
                new MatchAppearanceRequest(playerId, null, 45, false, Position.FORWARD,
                        null, null, null, null),
                String.class);
        assertThat(duplicate.getStatusCode().value()).isEqualTo(409);

        TopScorerResponse[] scorers = get("/api/teams/" + home + "/top-scorers",
                TopScorerResponse[].class).getBody();
        assertThat(scorers).hasSize(1);
        assertThat(scorers[0].playerId()).isEqualTo(playerId);
        assertThat(scorers[0].goals()).isEqualTo(2);

        assertThat(get("/api/players/" + playerId + "/appearances",
                AppearancePage.class).getBody().content()).hasSize(1);
    }

    @Test
    @DisplayName("Oyuncu güncelleme: adres opsiyonel (null=dokunma, []=sil, liste=değiştir)")
    void updatePlayerAddressSemantics() {
        ClubResponse club = post("/api/clubs",
                new ClubRequest("Guncelleme FC", 1990, "TR", "Konya"), ClubResponse.class).getBody();
        Long teamId = post("/api/teams", new TeamRequest("G Takimi", TeamCategory.SENIOR, club.id()),
                TeamResponse.class).getBody().id();

        Long playerId = post("/api/teams/" + teamId + "/players",
                new PlayerRequest("Kerem", "Akturkoglu", null, null, "TR", Position.FORWARD, 7,
                        List.of(new AddressDto(AddressType.HOME, "Ev Sk", "Istanbul", "Kadikoy", "TR", "34000"),
                                new AddressDto(AddressType.WORK, "Is Cd", "Ankara", "Cankaya", "TR", "06000"))),
                PlayerResponse.class).getBody().id();
        assertThat(get("/api/players/" + playerId, PlayerResponse.class).getBody().addresses()).hasSize(2);

        PlayerResponse afterNull = put("/api/players/" + playerId,
                new PlayerRequest("Kerem", "Akturkoglu", null, null, "TR", Position.FORWARD, 77, null),
                PlayerResponse.class).getBody();
        assertThat(afterNull.shirtNumber()).isEqualTo(77);
        assertThat(afterNull.addresses()).hasSize(2);

        PlayerResponse afterReplace = put("/api/players/" + playerId,
                new PlayerRequest("Kerem", "Akturkoglu", null, null, "TR", Position.FORWARD, 77,
                        List.of(new AddressDto(AddressType.HOME, "Yeni Sk", "Izmir", "Konak", "TR", "35000"))),
                PlayerResponse.class).getBody();
        assertThat(afterReplace.addresses()).hasSize(1);
        assertThat(afterReplace.addresses().getFirst().city()).isEqualTo("Izmir");

        assertThat(put("/api/players/" + playerId,
                new PlayerRequest("Kerem", "Akturkoglu", null, null, "TR", Position.FORWARD, 77, List.of()),
                PlayerResponse.class).getBody().addresses()).isEmpty();

        PlayerResponse foreign = put("/api/players/" + playerId,
                new PlayerRequest("Kerem", "Akturkoglu", null, null, "DE", Position.FORWARD, 77, null),
                PlayerResponse.class).getBody();
        assertThat(foreign.nationality()).isEqualTo("DE");
        assertThat(foreign.foreign()).isTrue();

        addPlayer(teamId, "Kaleci", "Bir", "TR", Position.GOALKEEPER, 1);
        addPlayer(teamId, "Kaleci", "Iki", "TR", Position.GOALKEEPER, 12);
        ResponseEntity<String> blocked = put("/api/players/" + playerId,
                new PlayerRequest("Kerem", "Akturkoglu", null, null, "DE", Position.GOALKEEPER, 77, null),
                String.class);
        assertThat(blocked.getStatusCode().value()).isEqualTo(409);
    }

    @Test
    @DisplayName("N+1 yok: takım listesi sorgu sayısı takım adedinden bağımsız")
    void teamListQueryCountDoesNotGrowWithTeams() {
        ClubResponse club = post("/api/clubs",
                new ClubRequest("Sorgu FC", 1980, "TR", "Adana"), ClubResponse.class).getBody();

        Long first = createTeamWithPlayers(club.id(), "Sorgu-1", 2);
        createTeamWithPlayers(club.id(), "Sorgu-2", 2);
        long smallListQueries = countQueries(() -> get("/api/teams?page=0&size=101", TeamPage.class));

        for (int i = 3; i <= 6; i++) {
            createTeamWithPlayers(club.id(), "Sorgu-" + i, 3);
        }

        long largeListQueries = countQueries(() -> get("/api/teams?page=0&size=102", TeamPage.class));

        assertThat(largeListQueries).isEqualTo(smallListQueries);

        assertThat(smallListQueries).isEqualTo(2);

        TeamPage page = get("/api/teams?page=0&size=103", TeamPage.class).getBody();
        assertThat(page.content()).filteredOn(t -> t.id().equals(first))
                .singleElement()
                .satisfies(t -> assertThat(t.playerCount()).isEqualTo(2));
    }

    private long countQueries(Runnable action) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        action.run();
        return statistics.getPrepareStatementCount();
    }

    private Long createTeamWithPlayers(Long clubId, String name, int playerCount) {
        Long teamId = post("/api/teams", new TeamRequest(name, TeamCategory.SENIOR, clubId),
                TeamResponse.class).getBody().id();
        for (int i = 1; i <= playerCount; i++) {
            addPlayer(teamId, name, "Oyuncu" + i, "TR", Position.MIDFIELDER, i);
        }
        return teamId;
    }

    private ResponseEntity<PlayerResponse> addPlayer(Long teamId, String first, String last,
                                                     String nationality, Position position, int shirt) {
        return post("/api/teams/" + teamId + "/players",
                new PlayerRequest(first, last, null, null, nationality, position, shirt, null),
                PlayerResponse.class);
    }

    private <T> ResponseEntity<T> post(String uri, Object body, Class<T> type) {
        return client.post().uri(uri).contentType(MediaType.APPLICATION_JSON).body(body)
                .exchange((req, res) -> {
                    if (type != String.class && !res.getStatusCode().is2xxSuccessful()) {
                        throw new AssertionError("POST " + uri + " -> HTTP "
                                + res.getStatusCode().value() + " : " + res.bodyTo(String.class));
                    }
                    return ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(type));
                });
    }

    private <T> ResponseEntity<T> postNoBody(String uri, Class<T> type) {
        return client.post().uri(uri)
                .exchange((req, res) -> {
                    if (type != String.class && !res.getStatusCode().is2xxSuccessful()) {
                        throw new AssertionError("POST " + uri + " -> HTTP "
                                + res.getStatusCode().value() + " : " + res.bodyTo(String.class));
                    }
                    return ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(type));
                });
    }

    private <T> ResponseEntity<T> put(String uri, Object body, Class<T> type) {
        return client.put().uri(uri).contentType(MediaType.APPLICATION_JSON).body(body)
                .exchange((req, res) -> {
                    if (type != String.class && !res.getStatusCode().is2xxSuccessful()) {
                        throw new AssertionError("PUT " + uri + " -> HTTP "
                                + res.getStatusCode().value() + " : " + res.bodyTo(String.class));
                    }
                    return ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(type));
                });
    }

    private ResponseEntity<Void> delete(String uri) {
        return client.delete().uri(uri)
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).build());
    }

    private <T> ResponseEntity<T> get(String uri, Class<T> type) {
        return client.get().uri(uri)
                .exchange((req, res) -> {
                    if (type != String.class && !res.getStatusCode().is2xxSuccessful()) {
                        throw new AssertionError("GET " + uri + " -> HTTP "
                                + res.getStatusCode().value() + " : " + res.bodyTo(String.class));
                    }
                    return ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(type));
                });
    }
}
