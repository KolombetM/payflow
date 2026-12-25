# PayFlow
 
A payment service built with Spring Boot 4 and PostgreSQL: user accounts, transfers on a double-entry ledger, idempotent payment requests, per-currency limits, scheduled reconciliation, and a transactional outbox for payment events with webhook endpoint registration.
 
PayFlow is a learning project. It re-implements, in Spring, the kind of payment backend I worked on in production (on a different framework), with the focus on correctness under concurrency, security and testing rather than on features.
 
> **Status: work in progress.**
 
---
 
## Features
 
**Payments and ledger**
- Customer accounts per currency; transfers between accounts; deposits that bring money into the system.
- Double-entry ledger: every payment writes two entries that sum to zero. The ledger is append-only (enforced by database triggers); balances are a cached value derived from it.
- Concurrency-safe transfers: pessimistic row locks taken in a fixed order (no lost updates, no deadlocks between opposite transfers), proven by multithreaded integration tests.
- Idempotent payment creation with a per-user `Idempotency-Key` header; expired keys are cleaned up by a scheduled job in batches.
- Daily and per-transaction limits per currency, stored in the database, changeable by admins, with a full audit history.
 
**Security**
- Stateless JWT authentication (Spring Security OAuth2 Resource Server, HS256 with a pinned algorithm and issuer validation), BCrypt password hashing.
- Roles `USER` / `ADMIN`, enforced twice: URL rules and method security (`@PreAuthorize`).
- Object-level authorization (protection against BOLA/IDOR): users only see and pay from their own accounts; someone else's resource is `404`.
- All errors, including `401`/`403` from the security filters, are RFC 9457 Problem Details.
 
**Operations**
- Ledger reconciliation (entries sum to zero, balances match the ledger, every payment has entries) — nightly and on demand, every run stored with its discrepancies.
- Transactional outbox: a payment event is written in the same transaction as the payment and published by a polling relay (`FOR UPDATE SKIP LOCKED`, safe with several instances).
- Webhook endpoints per user with server-generated secrets; each payment event fans out into one pending delivery per endpoint of the account owners.
 
## Tech stack
 
| | |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.2 (Spring Framework 7.1), Spring MVC, Spring Data JPA, Spring Security 7.2 |
| Persistence | PostgreSQL 17, Hibernate 7.4, Flyway 12 |
| API docs | springdoc-openapi (Swagger UI, `dev` profile only) |
| Testing | JUnit 6, Mockito 5, AssertJ, Testcontainers 2 (real PostgreSQL) |
| Build | Maven (wrapper included) |
 
## Architecture
 
```
 API client
     │  HTTP + JWT
     ▼
 Security filter chain ──► REST controllers ──► Services
                                                   │
                     one transaction: payment,     │
                     ledger entries, idempotency   │
                     key, outbox event             ▼
                                            ┌──────────────┐
 Outbox relay (every 5 s) ─────────────────►│              │
   reads outbox_events,                     │              │
   writes webhook_deliveries                │  PostgreSQL  │
                                            │              │
 Reconciliation (nightly / on demand) ─────►│              │
 Idempotency key cleanup (hourly) ─────────►│              │
                                            └──────────────┘
```
 
A payment, its ledger entries, its idempotency key and its outbox event commit in **one** transaction. Background jobs work only from what the database already holds, so a crash can delay processing of an event but never lose it or produce one for a payment that doesn't exist.
 
## Getting started
 
**Prerequisites:** JDK 25, Docker.
 
```bash
# 1. Start PostgreSQL
docker compose up -d
 
# 2. Run the application with the dev profile
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```
 
Flyway creates the schema on startup. In the `dev` profile:
- Swagger UI is available at <http://localhost:8080/swagger-ui.html>;
- a development admin account is created from `application-dev.yaml` (dev-only credentials);
- the JWT secret has a clearly marked dev-only default.
 
**Running outside `dev`** — configuration comes from environment variables, never from the repository:
 
| Variable | Required | Purpose |
|---|---|---|
| `PAYFLOW_JWT_SECRET` | yes | HMAC key for JWTs, at least 32 bytes (e.g. `openssl rand -base64 48`). The application refuses to start without it. |
| `PAYFLOW_ADMIN_EMAIL`, `PAYFLOW_ADMIN_PASSWORD` | no | Creates the first admin on startup if it doesn't exist. |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | yes | Database connection. |
 
## API overview
 
| Method | Path | Who | Description |
|---|---|---|---|
| `POST` | `/auth/register` | anyone | Register a user |
| `POST` | `/auth/login` | anyone | Get an access token |
| `POST` | `/accounts` | user | Open an account |
| `GET` | `/accounts` | user | Own accounts (paged) |
| `GET` | `/accounts/{id}` | owner | Account details |
| `GET` | `/accounts/{id}/payments` | owner | Payments of an account (paged) |
| `POST` | `/payments` | owner of the sender account | Transfer (requires `Idempotency-Key`) |
| `GET` | `/payments/{id}` | sender or recipient owner | Payment details |
| `POST` | `/webhook-endpoints` | user | Register a webhook URL; the secret is returned only here |
| `GET` | `/webhook-endpoints` | user | Own active endpoints (without secrets) |
| `DELETE` | `/webhook-endpoints/{id}` | owner | Deactivate an endpoint |
| `POST` | `/admin/deposits` | admin | Credit a customer account (requires `Idempotency-Key`) |
| `GET` / `PUT` | `/admin/limits/{currency}` | admin | Read / change currency limits |
| `GET` | `/admin/limits/{currency}/history` | admin | Limit change history (paged) |
| `POST` | `/admin/reconciliation-runs` | admin | Run reconciliation now |
| `GET` | `/admin/reconciliation-runs` | admin | Reconciliation history (paged) |
| `GET` | `/admin/reconciliation-runs/{id}` | admin | One run with its discrepancies |
 
### Example
 
```bash
# Register and log in
curl -s -X POST localhost:8080/auth/register -H 'Content-Type: application/json' \
     -d '{"email":"alice@example.com","password":"correct-horse-battery"}'
 
TOKEN=$(curl -s -X POST localhost:8080/auth/login -H 'Content-Type: application/json' \
     -d '{"email":"alice@example.com","password":"correct-horse-battery"}' | jq -r .accessToken)
 
# Open a EUR account
curl -s -X POST localhost:8080/accounts -H "Authorization: Bearer $TOKEN" \
     -H 'Content-Type: application/json' -d '{"ownerName":"Alice","currency":"EUR"}'
 
# Transfer (the same Idempotency-Key on a retry returns the original payment)
curl -s -X POST localhost:8080/payments -H "Authorization: Bearer $TOKEN" \
     -H 'Content-Type: application/json' -H 'Idempotency-Key: order-42' \
     -d '{"fromAccountId":"<your-account-id>","toAccountId":"<other-account-id>","amount":25.00}'
```
 
The [`http/`](http) folder contains ready-to-run IntelliJ HTTP Client scenarios for every area (auth, accounts, payments, idempotency, admin); each run registers fresh users, so they don't depend on the state of the database.
 
## Tests
 
```bash
./mvnw test   # Docker must be running: integration tests use Testcontainers
```
 
160+ tests on several levels:
- **unit** (plain Java and Mockito) — business rules, token issuing and validation;
- **web slice** (`@WebMvcTest` with the real security configuration) — status codes, Problem Details, JSON contracts, URL-level security;
- **integration** (`@SpringBootTest` on real PostgreSQL) — transactions and concurrency, method security, the outbox and webhook fan-out, scheduled jobs called directly;
- **end to end over HTTP** — real login and real tokens through the whole security filter chain, ownership and role checks with real users.
 
PostgreSQL in a container instead of H2, because the code relies on Postgres features: triggers, row locks (`FOR UPDATE`, `SKIP LOCKED`), partial indexes, `jsonb`, `timestamptz`.
 
## Project structure
 
```
src/main/java/dev/kolombetm/payflow/
├── account       accounts, ownership checks
├── payment       transfers, deposits
├── ledger        ledger entries, reconciliation and its runs
├── limits        currency limits and their history
├── idempotency   Idempotency-Key storage and cleanup
├── outbox        outbox events, payload, relay
├── webhook       endpoints, deliveries, fan-out
├── scheduling    @Scheduled jobs
├── security      filter chain, Problem Details for 401/403
├── user          users, auth (JWT), admin endpoints, admin bootstrap
└── common        error handling, paging DTO
src/main/resources/db/migration   Flyway migrations (V1–V20)
http/                             executable API scenarios
```
 
## Key design decisions
 
The main decisions and their reasons:
 
- **Pessimistic locking for money movement**, in a fixed order by account id — transfers on the same account are common, and optimistic retries would push conflict handling to clients.
- **Idempotency keys scoped per user** and stored in the same transaction as the payment; only successful operations are stored, so a rejected request can be retried with the same key.
- **The database is the last line of defence:** named check constraints, foreign keys and append-only triggers guard every write path, not only the application's.
- **Flyway owns the schema**, Hibernate only validates it (`ddl-auto: validate`); applied migrations are never edited.
- **Role checks at the entry points, not in the core:** scheduled jobs run without a user, so reconciliation has a role-checked manual entry point and an unchecked scheduled one.
- **Transactional outbox instead of sending from the payment transaction** — no message about a payment that rolled back, no lost message after a crash; delivery is at-least-once and receivers deduplicate by event id.
- **One delivery per (event, endpoint)** instead of sending from the relay — each receiver gets its own state, and the relay itself never touches the network.
- **Webhook secrets are generated by the server and shown once** — the server can't verify the strength of a client-chosen secret, and a secret returned by every `GET` would leak through logs and caches.
 
## Known limitations
 
- Access tokens are short-lived (15 min) but can't be revoked; there are no refresh tokens.
- Webhook secrets are stored in plain text; production systems would encrypt them with a key from a KMS.
- Webhook deliveries are recorded but not yet sent over HTTP.
- Webhook URLs are only checked for scheme and host; private and loopback addresses are not rejected.
- Sorting by an unknown property (`?sort=foo`) is not mapped to `400` yet.
- Scheduled jobs run on every instance; there is no lock between instances.
 
