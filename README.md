# Food Rescue Marketplace Backend

[![CI](https://github.com/Aghefendi/Food-rescue/actions/workflows/ci.yml/badge.svg)](https://github.com/Aghefendi/Food-rescue/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

Backend API for a food-rescue marketplace where merchants publish discounted surprise bags from unsold inventory and customers discover, reserve, pay, and redeem them before pickup.

This repository is positioned as a portfolio project, but it is built with production-oriented concerns in mind:
- role-aware JWT security
- signed payment callback handling
- PostGIS-based location search
- Redis-backed rate limiting with local fallback
- scheduled workers protected by ShedLock
- CI, Docker, and automated test coverage

## Architecture

```mermaid
flowchart TD
    Client[Mobile or Web Client] --> API[Spring Boot API]

    subgraph API["Modular Monolith"]
        AUTH[Auth]
        DISC[Discovery]
        BAGS[Bags]
        ORD[Orders]
        PAY[Payments]
        STORE[Stores]
        NOTIF[Notifications]
        CONS[Consents]
        SHARED[Shared Security and Audit]
    end

    API --> PG[(PostgreSQL + PostGIS)]
    API --> REDIS[(Redis)]

    ORD -. state changes .-> PAY
    ORD -. events .-> NOTIF
    BAGS -. publish events .-> NOTIF

    WORK1[ReserveTimeoutWorker] -.-> ORD
    WORK2[OrderNoShowWorker] -.-> ORD
    WORK3[NotificationDigestWorker] -.-> NOTIF
```

### Persistence approach

This codebase uses a hybrid persistence model:
- JPA entities and repositories for straightforward aggregate CRUD such as users, stores, merchant membership, pickup slots, and bag management
- JDBC repositories for query-heavy and state-transition-heavy flows such as discovery, orders, payments, audit reads, and consent reads/writes

That mix is intentional. The repository is not "JDBC only"; it is closer to "JPA for aggregates, JDBC for workflow-heavy modules."

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language | Java 21 |
| Framework | Spring Boot 3.3.5 |
| Security | Spring Security, OAuth2 Resource Server, JWT |
| Database | PostgreSQL 16 + PostGIS 3.4 |
| Cache / rate limit | Redis + Caffeine fallback |
| API docs | SpringDoc OpenAPI |
| Background jobs | Spring Scheduler + ShedLock |
| Testing | JUnit 5, MockMvc, Testcontainers |
| Packaging | Maven, Docker, Docker Compose |

## Core Features

- OTP-based mock auth flow for local development, with Firebase token login available when Firebase is configured
- Nearby bag discovery using PostGIS distance and radius queries
- Merchant onboarding, moderation, and store management
- Surprise bag publishing and inventory management
- Order reservation, cancellation, redemption, and no-show handling
- Payment attempt tracking with idempotency keys and signed callback verification
- Favorite stores, device registration, notification preferences, and digest job enqueueing
- Consent recording and admin audit log access

## Security Notes

- JWT-protected application endpoints with role-aware access control
- Additional endpoint-level role checks through a dedicated `RoleGuardFilter`
- Token blacklist support for logout when Redis is available
- Rate limiting with Redis as the primary store and Caffeine as the in-memory fallback
- HMAC-style signature verification for payment callbacks
- Security headers including CSP, HSTS, frame denial, referrer policy, and permissions policy
- Audit logging for sensitive admin and merchant actions
- Production fail-fast guard that prevents mock auth from starting under the `prod` profile

## API Surface

### Public and auth endpoints

- `POST /auth/login`
- `POST /auth/verify`
- `POST /auth/logout`
- `POST /auth/firebase`
- `POST /auth/refresh`
- `GET /v1/bags/nearby`
- `GET /v1/stores/{storeId}`
- `POST /v1/payments/iyzico/callback`

### Customer endpoints

- `GET /v1/orders/active`
- `GET /v1/orders/history`
- `POST /v1/orders/reserve`
- `POST /v1/orders/{id}/cancel`
- `POST /v1/payments/iyzico/init`
- `POST /v1/devices`
- `POST /v1/favorites/{storeId}`
- `DELETE /v1/favorites/{storeId}`
- `GET /v1/favorites`
- `PATCH /v1/notification-preferences`
- `POST /v1/consents`
- `GET /v1/consents`

### Merchant endpoints

- `GET /v1/merchant/stores`
- `POST /v1/merchant/stores/onboard`
- `PATCH /v1/merchant/stores/{id}`
- `PUT /v1/merchant/stores/{id}/pickup-slots`
- `GET /v1/merchant/stores/{id}/pickup-slots`
- `POST /v1/merchant/batches`
- `PATCH /v1/merchant/batches/{id}`
- `POST /v1/merchant/batches/{id}/publish`
- `POST /v1/merchant/batches/{id}/pause`
- `GET /v1/merchant/batches`
- `GET /v1/merchant/orders`
- `GET /v1/merchant/orders/summary`
- `POST /v1/merchant/orders/{id}/redeem`

### Admin endpoints

- `GET /v1/admin/stores/pending-applications`
- `POST /v1/admin/stores/{id}/approve`
- `POST /v1/admin/stores/{id}/reject`
- `GET /v1/admin/audit-logs`
- `GET /v1/admin/payments/webhooks`
- `POST /v1/admin/orders/{id}/refund`

## Local Run

### Prerequisites

- Java 21+
- Docker and Docker Compose

### Quick start with Docker

```bash
cp .env.example .env
docker compose up --build -d

# app health is exposed on the management port
curl http://localhost:9090/actuator/health
```

Application URLs:
- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- Actuator health/info/prometheus: `http://localhost:9090/actuator`

### Local development without containerizing the app

```bash
docker compose up -d postgres redis
cp .env.example .env
mvn clean package -DskipTests
java -jar target/backend-0.0.1-SNAPSHOT.jar
```

## Development Auth Flow

For local development through Docker Compose, mock auth is enabled by default and uses a fixed OTP.

- `MOCK_AUTH_ENABLED=true`
- `MOCK_FIXED_OTP=000000`

Example flow:

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"phoneE164":"+100551234567","roles":["CUSTOMER"]}'

curl -X POST http://localhost:8080/auth/verify \
  -H "Content-Type: application/json" \
  -d '{"loginId":"<loginId>","otpCode":"000000"}'
```

The `prod` profile contains a guard that refuses to start if mock auth is enabled.

## Testing

### Unit and default test suite

```bash
mvn test
```

This runs the Surefire suite. In the current project setup, `*IT` and `*IntegrationTest` classes are excluded from the default `mvn test` phase.

### Integration test profile

```bash
mvn verify -Pintegration-test
```

### Live API regression script

After the Docker stack is running:

```bash
bash api-test.sh
```

The repository currently contains 65 Java test source files across controller, service, repository, worker, security-filter, and integration coverage, plus the live API regression script.

## Database and Demo Data

Flyway manages the schema under `src/main/resources/db/migration`.

Highlights:
- geographic store coordinates with PostGIS `geography(Point, 4326)`
- order event log for lifecycle tracking
- idempotency storage for reservation and payment attempts
- notification job queue tables
- audit log and consent records

The project also includes a seed migration for local/demo usability:
- `V20__seed_test_data.sql` activates demo store data and published batches so discovery and API demos work immediately after startup

If you want a stricter production story, treat that migration as demo seed data rather than business-critical bootstrap state.

## Configuration

See [.env.example](.env.example) for the full list. The most important settings are:

| Variable | Required | Description |
| --- | --- | --- |
| `JWT_SECRET` | Yes | JWT signing secret, at least 64 characters |
| `POSTGRES_PASSWORD` | Yes | PostgreSQL password |
| `REDIS_PASSWORD` | Yes | Redis password |
| `QR_SIGNATURE_SECRET` | Yes | QR token signing secret |
| `IYZICO_SIGNATURE_SECRET` | Yes | Callback signature verification secret |
| `FIREBASE_PROJECT_ID` | No | Enables Firebase auth wiring when set |
| `FIREBASE_CREDENTIALS_JSON` | No | Inline Firebase credentials JSON |

## CI

GitHub Actions currently:
- runs Maven verify on push and pull request
- provisions PostgreSQL and Redis service containers
- builds the Docker image on `main`

## Notes for Reviewers

- The project intentionally mixes JPA and JDBC depending on the job.
- Payment handling is centered on payment attempt orchestration and signed callback processing; the checkout URL is generated from configured provider base URL rather than by calling a live provider SDK.
- Notification support currently covers device-token storage, preferences, favorites, and job enqueueing infrastructure.

## License

MIT
