# Wallet Service

[![CI](https://github.com/novitanurmalasari/wallet-service/actions/workflows/ci.yml/badge.svg)](https://github.com/novitanurmalasari/wallet-service/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-6db33f)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-336791)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

A digital wallet REST API: open accounts, top up, withdraw and transfer money.

It focuses on the problems that make payment systems hard to get right:

- **No double charges.** Every request that moves money carries an `Idempotency-Key`. A retried
  request (a timeout, a double click, a network error) returns the original result instead of
  moving the money twice, even when the retries arrive at the same moment.
- **No lost updates under load.** Accounts are locked row by row, always in the same order, so
  hundreds of parallel transfers neither corrupt balances nor deadlock.
- **An auditable ledger.** Every balance change is written as an immutable ledger entry, so each
  balance can be rebuilt and checked as the sum of its entries.
- **Exact money.** Amounts are `BigDecimal` with two decimals, stored as `NUMERIC(19,2)`, never
  `double`.

![Live demo page: two wallets, a retried transfer, 20 parallel transfers and a ledger check](docs/demo.png)

*The demo page at http://localhost:8080 calls the real API: a retried transfer is charged once,
20 parallel transfers never overdraw, and the statement always adds up to the balance.*

## Tech stack

| Area | Choice |
|---|---|
| Language / framework | Java 21, Spring Boot 3.5 (Web MVC, Data JPA, Validation, Actuator) |
| Database | PostgreSQL 16, schema migrations with Flyway |
| API docs | OpenAPI 3 + Swagger UI (springdoc) |
| Errors | RFC 9457 problem details with stable error codes |
| Tests | JUnit 5, MockMvc, AssertJ, Testcontainers (real PostgreSQL in Docker) |
| Delivery | Multi-stage Dockerfile (non-root, health check), Docker Compose, GitHub Actions CI |

## Architecture

```mermaid
flowchart LR
    Client -->|HTTP + Idempotency-Key| API[REST controllers]
    API --> IDEM[IdempotentExecutor]
    IDEM --> MOVE[MoneyMovementService]
    API --> ACC[AccountService]
    MOVE -->|SELECT ... FOR UPDATE| DB[(PostgreSQL)]
    ACC --> DB
    IDEM -->|idempotency_keys| DB
```

```
src/main/java/io/github/novitanurmalasari/wallet
├── account       Account entity, open / freeze / statement, REST endpoints
├── transaction   Top-ups, withdrawals, transfers (MoneyMovementService)
├── ledger        Immutable ledger entries and the account statement
├── idempotency   Idempotency-Key handling
├── common        Errors (problem details), money, paging
└── config        Clock, OpenAPI
```

### Data model

| Table | Holds |
|---|---|
| `accounts` | Owner, currency, current balance (`CHECK balance >= 0`), status, optimistic-lock version |
| `transactions` | One row per money movement: type, amount, source and/or target account |
| `ledger_entries` | One row per balance change: signed amount and the balance after it. A transfer writes two entries that add up to zero. |
| `idempotency_keys` | Key, hash of the request, and the stored response |

## Design decisions

### Idempotency without race conditions

```mermaid
sequenceDiagram
    participant C1 as Request 1
    participant C2 as Retry (same key)
    participant DB as PostgreSQL
    C1->>DB: BEGIN; INSERT key ... ON CONFLICT DO NOTHING (1 row)
    C2->>DB: BEGIN; INSERT key ... ON CONFLICT DO NOTHING
    Note over C2,DB: blocks on the primary key until request 1 ends
    C1->>DB: lock accounts, move money, store response; COMMIT
    DB-->>C2: 0 rows inserted (key exists)
    C2->>DB: read stored response
    C2-->>C2: return it with Idempotent-Replayed: true
```

- The key is inserted **in the same database transaction** as the money movement, **before** the
  movement runs. PostgreSQL makes a second request with the same key wait for the first to finish,
  so the work runs exactly once.
- If the first request fails (for example, insufficient funds), its transaction rolls back together
  with the key, so the client can safely retry with the same key.
- The key is bound to a SHA-256 hash of the endpoint and the body. Reusing a key for a different
  request returns `422 IDEMPOTENCY_KEY_REUSED` instead of silently returning an unrelated result.
- `100` and `100.00` are treated as the same amount, so a client that formats numbers differently
  on retry still gets the replay.

### Locking and deadlock avoidance

Money movements load accounts with `SELECT ... FOR UPDATE` (pessimistic locking): under contention
this is simpler and more predictable than optimistic retries. A transfer locks both accounts **in
ascending id order**, so two opposite transfers (A to B and B to A) can never each hold one lock
while waiting for the other. The `@Version` column adds a second line of defence for updates that
do not go through the lock.

### Database as the last guard

The schema repeats the most important rules as constraints (`balance >= 0`, `amount > 0`,
non-zero ledger amounts), so even a bug in the application cannot store a negative balance.

## Run it

Requirements: Docker. (Java 21 only if you want to run it outside Docker.)

```bash
docker compose up -d --build
```

- Live demo page: http://localhost:8080
- API: http://localhost:8080/api/v1
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

PostgreSQL is published on port `5452` so it does not clash with a local database. If 8080 or 5452
is taken, pick other ports: `APP_PORT=8081 DB_PORT=5462 docker compose up -d --build`. To run the app
from your IDE instead, start only the database (`docker compose up -d db`) and run
`./mvnw spring-boot:run`.

| Variable | Default |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5452/wallet` |
| `DB_USERNAME` / `DB_PASSWORD` | `wallet` / `wallet` |

## API

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/accounts` | Open an account (balance 0) |
| `GET` | `/api/v1/accounts/{id}` | Account and current balance |
| `PATCH` | `/api/v1/accounts/{id}/status` | Freeze (`FROZEN`) or reactivate (`ACTIVE`) |
| `GET` | `/api/v1/accounts/{id}/statement?page=0&size=20` | Ledger entries, newest first |
| `POST` | `/api/v1/accounts/{id}/top-ups` | Add money ¹ |
| `POST` | `/api/v1/accounts/{id}/withdrawals` | Take money out ¹ |
| `POST` | `/api/v1/transfers` | Move money between two accounts ¹ |
| `GET` | `/api/v1/transactions/{id}` | One transaction |

¹ Requires an `Idempotency-Key` header (1–100 visible ASCII characters, for example a UUID).

### Example

```bash
# Open two accounts
curl -s -X POST localhost:8080/api/v1/accounts -H 'Content-Type: application/json' \
  -d '{"ownerName":"Alice","currency":"IDR"}'
curl -s -X POST localhost:8080/api/v1/accounts -H 'Content-Type: application/json' \
  -d '{"ownerName":"Bob","currency":"IDR"}'

# Top up Alice
curl -s -X POST localhost:8080/api/v1/accounts/$ALICE/top-ups \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: topup-001' \
  -d '{"amount":500000,"description":"Bank transfer"}'

# Transfer to Bob. Sending this exact request again returns the same transaction
# with the header "Idempotent-Replayed: true", and Alice is charged only once.
curl -s -i -X POST localhost:8080/api/v1/transfers \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: order-42' \
  -d "{\"sourceAccountId\":\"$ALICE\",\"targetAccountId\":\"$BOB\",\"amount\":125000,\"description\":\"Dinner\"}"
```

```json
{
  "id": "1be88d72-9a25-4356-90d3-ea0c0d761633",
  "type": "TRANSFER",
  "amount": 125000.00,
  "currency": "IDR",
  "sourceAccountId": "22e11747-96d4-43bb-9e4e-99bfd5f3a8ac",
  "targetAccountId": "7183ce5e-73e0-4626-a64f-5d7a2df0907b",
  "description": "Dinner",
  "createdAt": "2026-12-07T10:35:23.861385Z"
}
```

Errors use problem details with a stable `code`; all codes are listed in [docs/errors.md](docs/errors.md).

## Tests

```bash
./mvnw verify
```

Needs Docker: Testcontainers starts a real PostgreSQL 16, so locking, constraints and migrations are
tested exactly as they behave in production. The suite covers:

- **API behaviour**: validation, problem details, frozen accounts, currency rules, paging.
- **Idempotency**: replays, reused keys, failed requests not consuming the key, and 10 parallel
  requests with the same key moving the money once.
- **Concurrency**: 400 random transfers between 4 accounts on 16 threads. Afterwards no money was
  created or lost, no balance is negative, and every balance equals the sum of its ledger entries.
  Removing the row locks makes this test fail.
- **Demo page**: served at `/` and pointing at the versioned API.

## Possible next steps

- Authentication (OAuth2 resource server) and per-owner access checks
- Transactional outbox + Kafka to publish `TransferCompleted` events
- Expiry job for old idempotency keys
- Multi-currency transfers with exchange rates
- Metrics and tracing (Micrometer, OpenTelemetry)

## License

[MIT](LICENSE)
