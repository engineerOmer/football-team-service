# Case Study — Football Team Service with Event-Driven Architecture

<p align="center">
  <img src="docs/images/architecture.svg" alt="Football Team Service architecture" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-25-orange" alt="Java 25">
  <img src="https://img.shields.io/badge/Spring%20Boot-4.1.0-brightgreen" alt="Spring Boot 4.1.0">
  <img src="https://img.shields.io/badge/PostgreSQL-Flyway-blue" alt="PostgreSQL + Flyway">
  <img src="https://img.shields.io/badge/Kafka-Outbox-yellow" alt="Kafka + Outbox">
  <img src="https://img.shields.io/badge/tests-65%20passing-success" alt="Tests">
  <img src="https://img.shields.io/badge/license-MIT-lightgrey" alt="MIT License">
</p>

---

## Information

A REST service that manages football **clubs, teams and players**, extended into an
**event-driven modular monolith**.

The assignment itself is small — CRUD over teams and players with three squad rules.
This project treats that as the *backbone* and builds concentric rings around it: player
history, per-match statistics, an event pipeline and full observability. Every technology
here has a **real job in the domain**, not a decorative one.

**Functional requirements (from the case):**

1. List football teams
2. List the players of a selected team by its ID
3. Update or delete a team by its ID
4. Add or remove players of a selected team

**Squad rules:** a team may have at most **18 players**, at most **6 foreign** players and
at most **2 goalkeepers**.

---

## Architecture

An **event-driven modular monolith**: a single deployable, modular inside, with domain events
flowing through an outbox into Kafka and projected into Elasticsearch.

```mermaid
flowchart LR
    Client[Client] -->|JSON / REST| Controller
    Controller --> Service
    Service --> Rules[SquadRuleValidator<br/>18 / 6 / 2]
    Service --> Repository
    Repository --> PG[(PostgreSQL)]
    Service --> Cache[(Redis<br/>cache-aside)]
    Service --> Outbox[(outbox_event)]
    Outbox --> Relay[OutboxRelay]
    Relay --> Kafka[(Kafka)]
    Kafka --> ES[(Elasticsearch)]
    Kafka --> MQ[(RabbitMQ)]
    Service --> Metrics[Micrometer] --> Prom[(Prometheus)] --> Graf[Grafana]
```

---

## Domain Model

The key decision: **a Club (organization) is not a Team (squad)**. People are modelled with
**composition** — `Identity` and `Address` are `@Embeddable` value objects shared by entities,
not an inheritance hierarchy.

```mermaid
erDiagram
    CLUB          ||--o{ TEAM             : "owns"
    TEAM          ||--o{ PLAYER           : "CURRENT squad (max 18)"
    PLAYER        ||--o{ PLAYER_SPELL     : "history"
    TEAM          ||--o{ PLAYER_SPELL     : ""
    PLAYER        ||--o{ TRANSFER         : "transfer event"
    PLAYER        ||--o{ ADDRESS          : "0..*"
    SEASON        ||--o{ MATCH_FIXTURE    : ""
    TEAM          ||--o{ MATCH_FIXTURE    : "home / away"
    MATCH_FIXTURE ||--o{ MATCH_APPEARANCE : ""
    PLAYER        ||--o{ MATCH_APPEARANCE : ""
    TEAM          ||--o{ MATCH_APPEARANCE : "team played for"
```

Three different questions, three different structures:

| Question | Answer |
|---|---|
| Which team is the player in **right now**? | `Player.team` — fast path, drives the squad rules |
| Which teams did they play for **in the past**? | `PlayerSpell` (+ `Transfer` for the commercial record) |
| What did they **do** at that team? | `MatchAppearance` — the single source of truth for statistics |

**Core principle:** a statistic is not a property of the player, it is a property of the
**player × team × match** relation. That is why `Player` has no `goals` field — totals are
derived with `SUM` and never stored.

`MatchAppearance` carries its **own `team_id`**, so "how many goals did he score *at that club*"
stays correct even after a transfer.

Statistics are grouped with composition into four `@Embeddable` value objects:
`AttackingStats`, `DefensiveStats`, `GoalkeepingStats`, `DisciplineStats`.

---

## Business Rules

| Rule | Limit | Implementation |
|---|---|---|
| Squad size | 18 | `squad.size() >= maxPlayers` |
| Foreign players | 6 | derived: `player.nationality != club.country` |
| Goalkeepers | 2 | `Position.GOALKEEPER` count |

- Limits are **configuration-driven** (`app.squad.rules.<CATEGORY>` in `application.yaml`).
  A category that is not configured has **no rules** — that is how youth teams are exempt.
- The same validator runs on **player creation and transfers** (the destination squad is checked).
- A violation returns **HTTP 409** with an RFC 7807 `ProblemDetail` body and increments
  `football_squad_rule_violations_total{rule="..."}`.

```json
{
  "title": "Kadro kuralı ihlali",
  "status": 409,
  "detail": "Bir takımda en fazla 2 kaleci tanımlanabilir.",
  "instance": "/api/teams/1/players"
}
```

---

## Event Flow

Adding a player, completing a transfer or recording match stats all follow the same path:

```mermaid
flowchart LR
    S["Service<br/>business change"] -->|same transaction| DB[("PostgreSQL<br/>domain table + outbox_event")]
    DB --> R["OutboxRelay<br/>@Scheduled 2s"]
    R -->|event-type header| K[("Kafka<br/>player-events")]
    K --> C[KafkaPlayerConsumer]
    C --> ES[("Elasticsearch<br/>projection")]
    C --> MQ[("RabbitMQ<br/>notification + DLQ")]
```

**Why an outbox?** "Write to the DB *and* publish to a broker" are two separate operations —
one can succeed while the other fails (*the dual-write problem*). The outbox writes the event
**in the same transaction** as the business change and lets a single component (the relay)
publish it. If the transaction rolls back, the event disappears with it.

**Role split:** Kafka is the durable, replayable **event log** that feeds projections.
RabbitMQ is the **task/notification queue** where routing, DLQ and retry actually shine.

**Idempotent projection:** whatever event arrives, the consumer calls `reindexPlayer(id)` —
it reads from the DB, recomputes totals and rewrites the document. Order or duplicates cannot
corrupt the index.

---

## API Documentation

Swagger UI: **http://localhost:8080/swagger-ui.html** · OpenAPI JSON: `/v3/api-docs`

### Clubs & Teams
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/clubs` | list clubs *(paged)* |
| `POST` | `/api/clubs` | create club |
| `GET` `DELETE` | `/api/clubs/{id}` | get / delete club |
| `GET` | `/api/teams` | **list teams** *(paged, cached)* |
| `POST` | `/api/teams` | create team |
| `PUT` `DELETE` | `/api/teams/{id}` | **update / delete team** |
| `GET` | `/api/teams/{id}/players` | **players of a team** *(not paged — a squad is ≤ 18 by rule)* |
| `POST` | `/api/teams/{id}/players` | **add player** — squad rules apply |
| `GET` | `/api/teams/{id}/top-scorers?seasonId=` | top scorers |

### Players
| Method | Endpoint | Description |
|---|---|---|
| `GET` `DELETE` | `/api/players/{id}` | get / **delete player** |
| `PUT` | `/api/players/{id}` | update profile — `addresses` optional: omit = leave untouched, `[]` = clear, list = replace. Position/nationality changes re-run the squad rules |
| `GET` | `/api/players/{id}/history` | team history (spells) |
| `POST` | `/api/players/{id}/transfer` | transfer — rules apply to the destination |
| `GET` | `/api/players/{id}/stats?seasonId=&teamId=` | aggregated stats (derived, cached) |
| `GET` | `/api/players/{id}/appearances` | per-match performance *(paged)* |
| `GET` | `/api/players/search?q=&nationality=&position=` | Elasticsearch search *(paged)* |
| `POST` | `/api/players/reindex` | rebuild the search index from the DB |

### Seasons & Matches
| Method | Endpoint | Description |
|---|---|---|
| `GET` `POST` | `/api/seasons` | list / create season |
| `GET` | `/api/matches?seasonId=` | list matches *(paged)* |
| `POST` | `/api/matches` | create match |
| `GET` | `/api/matches/{id}` | match detail |
| `GET` `POST` | `/api/matches/{id}/appearances` | list / record match performance |

**Paged responses** use a stable envelope:

```json
{ "content": [], "page": 0, "size": 20, "totalElements": 17, "totalPages": 1, "last": true }
```

---

## Example Requests

**1 — Create a club and a senior team**
```bash
curl -X POST http://localhost:8080/api/clubs -H "Content-Type: application/json" \
  -d '{"name":"Galatasaray","foundedYear":1905,"country":"TR","city":"Istanbul"}'
```
```bash
curl -X POST http://localhost:8080/api/teams -H "Content-Type: application/json" \
  -d '{"name":"Galatasaray A","category":"SENIOR","clubId":1}'
```

**2 — Add a player** (`foreign` is derived from nationality vs. club country)
```bash
curl -X POST http://localhost:8080/api/teams/1/players -H "Content-Type: application/json" \
  -d '{"firstName":"Mauro","lastName":"Icardi","nationality":"AR","position":"FORWARD","shirtNumber":9}'
```

**3 — Squad rule violation → 409**
```bash
curl -i -X POST http://localhost:8080/api/teams/1/players -H "Content-Type: application/json" \
  -d '{"firstName":"Third","lastName":"Keeper","nationality":"TR","position":"GOALKEEPER","shirtNumber":25}'
```

**4 — Transfer (history is preserved)**
```bash
curl -X POST http://localhost:8080/api/players/1/transfer -H "Content-Type: application/json" \
  -d '{"toTeamId":2,"type":"PERMANENT","fee":8500000,"currency":"EUR"}'
```
```bash
curl http://localhost:8080/api/players/1/history
```

**5 — Record match statistics**
```bash
curl -X POST http://localhost:8080/api/matches/1/appearances -H "Content-Type: application/json" \
  -d '{"playerId":1,"minutesPlayed":90,"starting":true,"position":"FORWARD",
       "attacking":{"goals":2,"assists":1,"shots":6,"shotsOnTarget":4,"keyPasses":3},
       "discipline":{"yellowCards":1,"redCards":0,"fouls":2}}'
```

**6 — Aggregated stats and search**
```bash
curl "http://localhost:8080/api/players/1/stats"
```
```bash
curl "http://localhost:8080/api/players/search?q=icardi&size=50"
```

---

## Worked example — a transfer that keeps history honest

The single most important modelling decision here is that **a statistic is not a property of the
player — it is a property of the `player × team × match` relation**. That is why `Player` has no
`goals` field.

Below is that decision under test. Every response is **captured from a running instance**, not
written by hand.

**1 — Add an Argentinian player to a Turkish club.** Nothing stores a "foreign" flag:

```jsonc
POST /api/teams/19/players   { "firstName":"Mauro", "lastName":"Demoicardi", "nationality":"AR", ... }

{ "id":133, "nationality":"AR", "foreign":true, "position":"FORWARD", "shirtNumber":9, "teamId":19, "active":true }
//                              ^^^^^^^^^^^^^^ derived from nationality != club.country
```

**2 — Record a match performance** (`POST /api/matches/12/appearances` — 2 goals, 1 assist), then
read the totals back:

```jsonc
GET /api/players/133/stats

{ "playerId":133, "teamId":null, "appearances":1, "minutesPlayed":90, "goals":2, "assists":1, ... }
```

```jsonc
GET /api/teams/19/top-scorers

{ "playerId":133, "firstName":"Mauro", "lastName":"Demoicardi", "goals":2, "assists":1 }
```

**3 — Transfer him to another team** (`POST /api/players/133/transfer` → `toTeamId: 20`).
The spell history closes the old period and opens a new one:

```jsonc
GET /api/players/133/history

[ { "teamId":19, "teamName":"Demo A", "startDate":"2026-08-10", "endDate":"2026-08-10", "active":false },
  { "teamId":20, "teamName":"Demo B", "startDate":"2026-08-10", "endDate":null,         "active":true  } ]
```

**4 — Now the point.** The player is no longer at team 19. Ask what he did *there*:

```jsonc
GET /api/players/133/stats?teamId=19        // AFTER the transfer

{ "playerId":133, "teamId":19, "appearances":1, "goals":2, "assists":1, ... }
//                             ^^^^^^^^^^^^^^^^^^^^^^^^^^ still correct
```

```jsonc
GET /api/teams/19/top-scorers               // AFTER the transfer

{ "playerId":133, "lastName":"Demoicardi", "goals":2, "assists":1 }   // still in team 19's list
```

Those two responses are only possible because `MatchAppearance` carries **its own `team_id`**.
Had the goal total been a column on `Player`, the transfer would have silently rewritten history —
the club he *used* to score for would have lost its own record.

**5 — And nobody touched the search index.** A few seconds later:

```jsonc
GET /api/players/search?q=demoicardi

{ "content":[ { "id":133, "teamId":20, "foreign":true, "appearances":1, "goals":2, "assists":1 } ], ... }
//                        ^^^^^^^^^^^ already the new team
```

The transfer wrote an event to the outbox **in the same transaction**, the relay published it to
Kafka, and the consumer re-projected the document. No manual reindex, no dual-write risk. Note
that the two answers disagree on purpose: *"what is true now"* (team 20) and *"what happened
then"* (2 goals for team 19) are different questions, and the model answers both.

---

## Postman

```text
Import postman/football-team-service.postman_collection.json
```

39 requests in 8 folders, ordered so you can run them top to bottom. `clubId`, `teamId`,
`playerId`, `seasonId` and `matchId` are **captured automatically** from earlier responses, so
you rarely have to edit anything.

| Variable | Default | Notes |
|---|---|---|
| `baseUrl` | `http://localhost:8080` | the only value you may need to change |
| `clubId`, `teamId`, `teamBId` | `1`, `1`, `2` | set by the create requests |
| `playerId`, `seasonId`, `matchId` | `1` | set by the create requests |

Three requests exist purely to document behaviour that is easy to get wrong:

- **`PUT` with `addresses` omitted / `[]` / a list** — the three address semantics side by side
- **3rd goalkeeper → 409** — the squad rule refusing a write
- **Raise log level without a restart** — `POST /actuator/loggers/...`

---

## Technologies

| Technology | Role |
|---|---|
| **Java 25**, **Spring Boot 4.1.0**, Maven | core |
| **PostgreSQL** + **Flyway** | source of truth, versioned schema (`ddl-auto: validate`) |
| **Redis** | cache-aside (`@Cacheable` / `@CacheEvict`) |
| **Apache Kafka** + **Outbox pattern** | durable, replayable domain event log |
| **RabbitMQ** | notification queue with DLQ + retry |
| **Elasticsearch** | player search projection |
| **Prometheus** + **Grafana** | metrics and dashboards (provisioned from files) |
| **Micrometer** | technical + business metrics |
| **Testcontainers**, JUnit 5, Mockito, AssertJ | testing |
| **springdoc-openapi** | Swagger UI |
| **Docker Compose** | one command brings up the whole stack |

---

## Getting Started

### Prerequisites
- **JDK 25**
- **Docker Desktop** (running)

### 1. Start the infrastructure
```bash
docker compose up -d
```
Brings up PostgreSQL, Redis, RabbitMQ, Elasticsearch, Kafka, Prometheus and Grafana.

> The app also has `spring-boot-docker-compose` on the classpath, so running it will start
> these services automatically if they are not up yet — but it will **never stop them**
> (`spring.docker.compose.lifecycle-management: start-only`). The infrastructure outlives the
> application on purpose: the default `start-and-stop` shut PostgreSQL and Kafka down every time
> the app was stopped from the IDE, and two app instances would fight over the same stack
> (`port 9092 already in use`).

### 2. Run the application
```bash
./mvnw spring-boot:run
```
Flyway applies `V1`–`V6`, Hibernate validates the schema, Tomcat starts on port `8080`.

### 3. Access
| Service | URL | Credentials |
|---|---|---|
| Application | http://localhost:8080 | — |
| Swagger UI | http://localhost:8080/swagger-ui.html | — |
| Health | http://localhost:8080/actuator/health | — |
| Prometheus metrics | http://localhost:8080/actuator/prometheus | — |
| Prometheus | http://localhost:9090 | — |
| Grafana | http://localhost:3000 | `admin` / `admin` *(override with `GRAFANA_ADMIN_PASSWORD`)* |
| PostgreSQL | `localhost:5433` | `myuser` / `secret` / `mydatabase` |

> Port `5433` is deliberate: it avoids clashing with a local PostgreSQL on `5432`.

---

## Configuration

Copy the sample file and adjust what you need — `docker compose` reads `.env` automatically:

```bash
cp .env.example .env
```

```env
# Grafana admin password. Defaults to 'admin' when unset.
# Only applied while the grafana-data volume is empty (first setup); afterwards the
# password lives in grafana.db.
GRAFANA_ADMIN_PASSWORD=admin
```

Everything else is tuned in `src/main/resources/application.yaml`:

| Key | Default | What it does |
|---|---|---|
| `app.squad.rules.SENIOR` | `18 / 6 / 2` | squad limits — **a category that is not listed has no rules at all** (that is how youth teams are exempt) |
| `app.squad.rules.RESERVE_U21` | `22 / 4 / 3` | a second category proving the limits are data, not code |
| `app.outbox.relay.enabled` | `true` | set to `false` to stop publishing to Kafka (integration tests do this) |
| `spring.cache.cache-names` | `teams, team, teamPlayers, playerStats` | ⚠️ fixed list — a new `@Cacheable` name must be added here too, or you get *"Cannot find cache named …"* |
| `spring.rabbitmq.listener.simple.retry.max-attempts` | `3` | after the last attempt the message is dead-lettered |
| `spring.kafka.consumer.group-id` | `football-es-projector` | consumer group for the Elasticsearch projection |
| `spring.jpa.hibernate.ddl-auto` | `validate` | Flyway owns the schema; Hibernate only verifies it matches |
| `logging.file.name` | `logs/football-team-service.json` | ECS JSON log file — this is what Filebeat ships |
| `management.endpoints.web.exposure.include` | `health, info, metrics, prometheus, loggers` | `loggers` lets you raise the log level **without a restart**, which matters because restarting destroys the state that produced the bug |

> **Not configurable yet:** the cache TTL (10 min, `CacheConfig.java`) and the outbox relay
> interval (2 s, `OutboxRelay.java`) are still code constants rather than properties.

---

## Testing

```bash
./mvnw test
```

**65 tests**, split across two layers:

| Layer | What it covers |
|---|---|
| **Unit (Mockito)** | squad rules and boundaries, configuration-driven limits, transfer logic, player update (address semantics, self-excluding rule counts), DLQ recovery, log masking |
| **Integration (Testcontainers)** | real PostgreSQL + Redis + RabbitMQ, end-to-end HTTP flows, Flyway migrations, N+1 query-count regression |

Integration tests start real containers, so **Docker must be running**.

### Coverage report

```bash
./mvnw verify
```
JaCoCo writes the HTML report to **`target/site/jacoco/index.html`** — open it in a browser.
Current coverage: **61.9 % instructions / 42 % branches**, with the `service` package at **79 %**.
No minimum threshold is enforced yet — a deliberate choice while the suite is still growing.

A note on one deliberate test: every cached endpoint is called **twice**. In cache-aside,
write and read are separate code paths — asserting only the first call hides serialization
bugs (this project had exactly such a bug, see `CacheConfig`).

---

## Observability

| Metric | Type | Meaning |
|---|---|---|
| `football_players_added_total` | counter | players added |
| `football_transfers_total{type}` | counter | transfers by type |
| `football_goals_recorded_total` | counter | goals recorded |
| `football_squad_rule_violations_total{rule}` | counter | rule violations per rule |
| `football_players_active` / `football_teams_active` | gauge | current counts (from DB) |
| **`football_outbox_pending`** | gauge | **is the relay falling behind?** |
| `football_outbox_published_total` / `_failures_total` | counter | relay success / failure |

Grafana is **provisioned from files** — datasources and dashboards under `monitoring/grafana/`
are mounted by Compose, so no manual import is needed.

> Counters live in application memory and **reset on restart**. This is normal — `rate()` and
> `increase()` handle counter resets correctly. Gauges read from the DB and are unaffected.

---

## GitHub Actions CI

`.github/workflows/ci.yml` runs on every push and pull request:

1. Checkout, set up **Temurin JDK 25** with Maven cache
2. `./mvnw -B verify` — unit **and** Testcontainers integration tests
   (GitHub's Ubuntu runners ship with Docker, so no extra service configuration is needed)
3. Upload the Surefire reports as a build artifact

---

## 📸 Screenshots

### Squad rules, live

The `18 / 6 / 2` rules are not just validation code — they are visible as data. The limit table
colours a team red the moment it sits on a boundary (6 foreign players, 2 goalkeepers), so a rule
violation is obvious before anyone reads a log line.

![Grafana — squad rules dashboard](screenshots/grafana-squad-rules.png)

### Derived statistics

Nothing here is stored as a total. Top scorers, assists, goalkeeper saves and discipline are all
aggregated from `MatchAppearance` rows with JPQL `SUM` at query time, which keeps them correct
after a transfer moves a player between teams.

![Grafana — performance dashboard](screenshots/grafana-performance.png)

<details>
<summary><b>Structured logging — Kibana</b> (click to expand)</summary>

Logs are ECS JSON, not text. That is what makes `errorType`, `errorKind`, `component` and
`httpStatus` searchable fields instead of substrings — the panels below are built on those fields.

![Kibana — application log dashboard](screenshots/kibana-logs-dashboard.png)

#### One request, three components, one id

This is the payoff. Filtering on a single correlation id returns the whole life of one HTTP call
as it crosses thread and process boundaries:

```
19:33:22   http     POST /api/teams/1/players -> 201 (304 ms)
19:33:24   kafka    PlayerAdded (id=132) -> Elasticsearch projection + notification
19:33:26   rabbit   retries exhausted, message routed to the dead-letter queue
```

The id is generated per request, survives into the outbox row, travels as a Kafka header, and is
re-attached to the MDC on the consumer side. A client can also supply its own via the
`X-Correlation-Id` header — it is echoed back on the response.

![Kibana — one correlation id across http, kafka and rabbit](screenshots/kibana-correlation-trace.png)

When a RabbitMQ message exhausts its retries, the dead-letter line still carries the
**correlation id** of the HTTP request that started it. Spring's default recoverer runs outside the
listener's MDC scope, so this id was empty until a custom `MessageRecoverer` read it from the
message headers instead — the trace used to break exactly where the work was lost.

![Kibana — DLQ with correlation id](screenshots/kibana-dlq-correlation.png)

</details>

<details>
<summary><b>Messaging &amp; metrics</b> (click to expand)</summary>

Each notification queue has its own dead-letter queue with 3 retries. `player.added.dlq` holding a
message is the deliberate failure demo, not a bug.

![RabbitMQ — queues and DLQs](screenshots/rabbitmq-queues.png)

Prometheus scrapes the application, RabbitMQ, Grafana and itself.

![Prometheus — target health](screenshots/prometheus-targets.png)

</details>

<details>
<summary><b>API — Swagger UI</b> (click to expand)</summary>

![Swagger UI — teams](screenshots/swagger-teams.png)
![Swagger UI — players](screenshots/swagger-players.png)
![Swagger UI — matches and clubs](screenshots/swagger-matches-clubs.png)

</details>

---

## Project Structure

```
football-team-service/
├── src/main/java/com/omerfarukteam/footballteamservice/
│   ├── controller/    REST endpoints
│   ├── service/       business logic + SquadRuleValidator
│   ├── repository/    Spring Data JPA + projections
│   ├── entity/        JPA entities
│   │   └── vo/        @Embeddable value objects (Identity, Address, stat groups)
│   ├── dto/           request/response records
│   ├── mapper/        entity <-> DTO
│   ├── event/         domain events
│   ├── messaging/     outbox, relay, Kafka consumer, RabbitMQ
│   ├── search/        Elasticsearch document + index service
│   ├── metrics/       business metrics
│   ├── exception/     ProblemDetail handlers
│   ├── enums/
│   └── config/        cache, kafka, rabbit, openapi, squad rules
├── src/main/resources/db/migration/   Flyway V1–V6
├── src/test/java/                     unit + Testcontainers tests
├── monitoring/                        prometheus.yml, grafana + filebeat provisioning
├── postman/                           importable Postman collection
├── screenshots/                       README images + how they were captured
├── .env.example                       copy to .env
└── compose.yaml
```

---

## License

Released under the **MIT License** — see [LICENSE](LICENSE).

---

## Author

**Ömer Faruk Şahin** — [github.com/engineerOmer](https://github.com/engineerOmer)
