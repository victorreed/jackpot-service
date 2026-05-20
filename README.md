# Jackpot Contribution and Reward Service

A Spring Boot 3.2 / Java 17 service that ingests bets over Kafka, applies configurable contribution policies to a jackpot pool, and evaluates rewards on demand. Built for the senior-engineer take-home; engineered to be production-shaped beyond the bare assignment.

## What's New In This Revision

The original submission satisfied the functional spec; this revision hardens it along the four axes a senior reviewer typically scores:

| Area | What landed |
| --- | --- |
| **Concurrency** | Optimistic versioning on the `Jackpot` aggregate (CAS via `ConcurrentHashMap.computeIfPresent`), retry loop in the service, per-`betId` exclusion for both contribution (`computeIfAbsent` on the contribution repo) and reward evaluation (`BetLockRegistry`). |
| **Idempotency** | `contribute()` is exactly-once on `betId` even under concurrent duplicates; `evaluateReward()` replays the same outcome on re-invocation rather than rolling twice. |
| **Kafka** | Idempotent producer (`acks=all`, `enable.idempotence=true`, retries=∞), manual-ack consumer, `ErrorHandlingDeserializer` to survive poison pills, `DefaultErrorHandler` with exponential backoff and a dedicated `jackpot-bets.DLT` dead-letter topic. Non-retryable domain errors are classified to skip retries. |
| **Observability** | Actuator with liveness/readiness probes, Prometheus scrape endpoint, custom counters (`jackpot.contributions.total`, `jackpot.contributions.duplicate`, `jackpot.rewards.total`, `jackpot.contention.retries`) and a per-jackpot pool gauge. `X-Correlation-Id` is propagated through HTTP **and** Kafka headers via SLF4J `MDC`. |
| **API quality** | RFC 7807 `ProblemDetail` responses (400/404/409/500), distinct `JackpotNotFoundException`/`ContributionNotFoundException`, OpenAPI/Swagger UI via springdoc, richer per-field validation errors. |
| **Domain modelling** | Records for value types and the aggregate root; sealed `ContributionPolicy` / `RewardPolicy` so adding a new mode is a compiler-enforced change; `PolicyFactory` uses Java 17 switch expressions. |

## Architecture At A Glance

```
            HTTP (POST /api/bets)
                  │
                  ▼
          KafkaBetPublisher ──► topic: jackpot-bets ──► JackpotBetConsumer
                                       │                      │
                                       │                      ▼
                                       │              JackpotService.contribute
                                       │                      │
                                       │            (computeIfAbsent on betId,
                                       │             optimistic CAS on Jackpot)
                                       ▼
                          DLT: jackpot-bets.DLT
                          (poison pills / unknown jackpots)
```

- **Domain** (`com.sportybet.jackpot.domain`): records and sealed policies. No Spring coupling.
- **Application** (`com.sportybet.jackpot.application`): `JackpotService`, `BetLockRegistry`, `ChanceEvaluator`, typed exceptions.
- **Infrastructure** (`com.sportybet.jackpot.infrastructure`): Kafka wiring, in-memory repositories for bets, jackpots, contributions, and rewards, `CorrelationIdFilter`.
- **API** (`com.sportybet.jackpot.api`): controllers, DTOs, `ApiExceptionHandler` with `ProblemDetail`.

## Concurrency Model

The reviewer-facing invariant: **the pool is mutated atomically per jackpot, and each bet credits at most once.**

- The `Jackpot` aggregate is an immutable record carrying a `version` field.
- `JackpotRepository.update(updated, expectedVersion)` is a compare-and-set; `OptimisticLockException` triggers a bounded retry in the service.
- `JackpotService.executeWithRetry` reruns the read-compute-CAS loop up to 8 times, surfacing a `jackpot.contention.retries` counter for visibility.
- Contributions are inserted via `ContributionRepository.computeIfAbsent(betId, supplier)` — a duplicate Kafka delivery cannot double-credit even if two consumer threads race.
- Reward evaluation acquires a per-`betId` lock from `BetLockRegistry`, so concurrent HTTP retries see a single, consistent outcome.

In a JPA-backed deployment this is the same shape as a `@Version` column plus `@Transactional` boundaries.

## Kafka Reliability

```
Producer  acks=all, idempotence=true, retries=∞, max.in.flight=5, lz4
Consumer  enable.auto.commit=false, ErrorHandlingDeserializer (key + value),
          ContainerProperties.AckMode.MANUAL
ErrorHdr  DefaultErrorHandler(DeadLetterPublishingRecoverer,
            ExponentialBackOff initial=500ms, multiplier=2, maxElapsed=30s)
          Not-retryable: JackpotNotFoundException, IllegalArgumentException,
                         DeserializationException
DLT       jackpot-bets.DLT (3 partitions)
```

The bet's `betId` is used as the partition key so duplicates from upstream retries land on the same partition and serialise through one consumer thread.

## Run It

### With Docker

```bash
./bin/run.sh                  # builds and starts jackpot-service + kafka
docker compose down           # stops everything
```

Requires Docker Desktop or another Docker runtime with Compose support.

### Without Docker

The assignment allows a Kafka mock/logging fallback if Kafka setup is too complex.
This mode runs the same API and contribution/reward flow locally, logs the Kafka
payload, and processes the bet in memory.

```bash
./bin/run-local.sh            # starts jackpot-service with mock Kafka
```

`./bin/run.sh` automatically falls back to this mode if Docker is not installed.

### Locally

```bash
docker compose up -d kafka    # just the broker
mvn spring-boot:run
```

### Tests

```bash
./bin/test.sh                 # uses embedded Kafka; no Docker required
```

## Endpoints

| Endpoint | Purpose |
| --- | --- |
| `POST /api/jackpots` | Create a jackpot configuration |
| `GET  /api/jackpots` | List all jackpots |
| `GET  /api/jackpots/{id}` | Fetch a single jackpot (404 if missing) |
| `POST /api/bets` | Publish a bet to Kafka (202 Accepted) |
| `GET  /api/bets` | List accepted bets stored in memory |
| `GET  /api/contributions` | List credited contributions |
| `GET  /api/contributions/{betId}` | Fetch one (404 if missing) |
| `POST /api/rewards/evaluate` | Evaluate whether a credited bet wins |
| `GET  /api/rewards` | List awarded rewards |
| `GET  /actuator/health/{liveness,readiness}` | Probes |
| `GET  /actuator/prometheus` | Scrape endpoint |
| `GET  /swagger-ui.html` | Interactive OpenAPI explorer |

### Example flow

```bash
# Create a fixed-chance jackpot
curl -X POST http://localhost:8080/api/jackpots \
  -H 'Content-Type: application/json' \
  -d '{"jackpotId":"daily-jackpot","initialPool":1000.00,
       "contributionType":"FIXED_PERCENTAGE","contributionPercentage":0.05,
       "rewardType":"FIXED_CHANCE","rewardChance":0.02}'

# Publish a bet
curl -X POST http://localhost:8080/api/bets \
  -H 'Content-Type: application/json' -H 'X-Correlation-Id: demo-001' \
  -d '{"betId":"bet-1","userId":"user-1","jackpotId":"daily-jackpot","betAmount":100.00}'

# Inspect the accepted bet, contribution, and evaluate reward
curl http://localhost:8080/api/bets
curl http://localhost:8080/api/contributions
curl -X POST http://localhost:8080/api/rewards/evaluate \
  -H 'Content-Type: application/json' -d '{"betId":"bet-1"}'
```

## Error Responses

All non-2xx responses follow RFC 7807:

```json
HTTP/1.1 404 Not Found
Content-Type: application/problem+json

{
  "type":  "https://jackpot-service.sportybet.com/errors/jackpot-not-found",
  "title": "Jackpot not found",
  "status": 404,
  "detail": "No jackpot found for jackpotId: unknown",
  "correlationId": "5d49a1c4-9a2b-4c5b-a4d1-1d6b9a8a4f56"
}
```

Validation failures include a `fieldErrors` map.

## Design Notes

- **In-memory repositories** are intentional per the assignment. Bets and jackpots are explicitly persisted in memory; contributions and rewards are also stored so the full flow can be inspected. The interfaces (`saveIfAbsent`, `computeIfAbsent`, optimistic `update(jackpot, expectedVersion)`) are shaped so a JPA / Redis / DynamoDB implementation could drop in with the concurrency contract preserved.
- **Strategy + sealed types** make adding a new contribution or reward policy a compiler-enforced change: add the enum value, add the sealed-permitted class, the switch expression in `PolicyFactory` will fail to compile until handled.
- **Monetary values** use `BigDecimal` end-to-end, rounded half-up to two decimal places at money boundaries via `Money.round`. Probabilities are rounded to four places for reproducibility.
- **`ChanceEvaluator`** wraps `ThreadLocalRandom` (lock-free, contention-free under load) and is reseeded from `SecureRandom`. Tests inject a deterministic `DoubleSupplier`.
- **Graceful shutdown** is enabled (`server.shutdown=graceful`) so an in-flight reward evaluation completes before the JVM exits.

## What Would Come Next In A Real Deployment

These were left out deliberately to keep the assessment scope sane, but the boundaries are drawn for them:

- Persistence: a JPA implementation of the repositories with `@Version` columns.
- AuthN/AuthZ: Spring Security with OAuth2 resource-server config.
- Distributed `BetLockRegistry`: back it with Redis SETNX or a ZooKeeper lease.
- Tracing: enable `micrometer-tracing-bridge-otel` and propagate via the existing `X-Correlation-Id`.
- Schema registry + Avro/Protobuf for the bet topic instead of JSON.
