# Food Rescue Marketplace

A Spring Boot microservices application for restaurants to publish surplus food and for customers to reserve and collect it. The system uses Eureka for discovery, a Spring Cloud Gateway for routing and JWT validation, PostgreSQL with one database per business service, OpenFeign for synchronous calls, and RabbitMQ for asynchronous events.

## Architecture

```mermaid
flowchart LR
    Clients[Customers and restaurants] --> GW[API Gateway :8080]
    GW --> US[User service :8081]
    GW --> OS[Offer service :8082]
    GW --> RS[Reservation service :8083]
    GW --> NS[Notification service :8084]
    GW --> AS[Analytics service :8085]

    GW -. service discovery .-> E[Eureka :8761]
    US -. register .-> E
    OS -. register .-> E
    RS -. register .-> E
    NS -. register .-> E
    AS -. register .-> E

    RS -- OpenFeign: offer lookup and stock --> OS
    US --> UDB[(user_db)]
    OS --> ODB[(offer_db)]
    RS --> RDB[(reservation_db)]
    NS --> NDB[(notification_db)]
    AS --> ADB[(analytics_db)]

    US -. domain events .-> MQ[RabbitMQ]
    OS -. domain events .-> MQ
    RS -. domain events .-> MQ
    MQ --> NS
    MQ --> AS
```

### Services

| Service | Port | Database | Responsibility |
|---|---:|---|---|
| Discovery server | 8761 | — | Eureka registry and dashboard |
| API gateway | 8080 | — | Routes requests, validates JWTs, strips client-supplied identity headers, blocks `/internal/` paths |
| User service | 8081 | `user_db` | Registration, login, JWT issuance, profiles, and seeded admin |
| Offer service | 8082 | `offer_db` | Restaurant offer lifecycle, search, expiry, and concurrency-safe stock updates |
| Reservation service | 8083 | `reservation_db` | Reservations, pickup codes, collection, Feign calls, and stock compensation |
| Notification service | 8084 | `notification_db` | Event-driven notifications and user subscriptions |
| Analytics service | 8085 | `analytics_db` | Event ingestion, idempotent processing, and aggregate queries |

The database column describes the Compose deployment. The local profile uses a separate in-memory H2 database for each business service. Compose publishes the gateway, Eureka dashboard, and RabbitMQ management UI; business service ports, PostgreSQL, and RabbitMQ's AMQP port remain on the internal Compose network.

### Synchronous and asynchronous communication

- **Synchronous:** Clients call business APIs through the gateway. Reservation service uses OpenFeign to read an offer and decrement or restore its stock. Offer reads use bounded retry; stock mutations are not retried. Resilience4j circuit breaking and a compensation path protect reservations when the offer call or reservation persistence fails.
- **Asynchronous:** User registration, offer creation, and reservation confirmation, cancellation, and collection emit events. In Compose, publishers send events to RabbitMQ; notification and analytics services consume them. Analytics records processed event IDs so redelivery is idempotent.

| Routing key | Event type |
|---|---|
| `user.registered` | `UserRegistered` |
| `offer.created` | `OfferCreated` |
| `reservation.confirmed` | `ReservationConfirmed` |
| `reservation.cancelled` | `ReservationCancelled` |
| `reservation.collected` | `ReservationCollected` |

## Run locally without Docker

Prerequisites: Java 17 or newer, Maven 3.9 or newer, and `curl` on `PATH`. Git is needed to clone the project. The scripts build the project, start the discovery server first, then start the gateway and five business services with the `local` profile.

**Windows PowerShell**

```powershell
.\scripts\run-local.ps1
# Stop the services started by the script:
.\scripts\run-local.ps1 -Stop
```

**Linux, macOS, or Git Bash**

```bash
./scripts/run-local.sh
# Stop the services started by the script:
./scripts/run-local.sh --stop
```

Both scripts print service health and URLs. The PowerShell script also waits until the gateway can reach the reservation service through Eureka. Logs and process IDs are written beneath the operating system's temporary directory in `food-rescue-local`.

| URL | Purpose |
|---|---|
| `http://localhost:8080` | API gateway |
| `http://localhost:8761` | Eureka dashboard |
| `http://localhost:8081/swagger-ui.html` | User service Swagger UI |
| `http://localhost:8082/swagger-ui.html` | Offer service Swagger UI |
| `http://localhost:8083/swagger-ui.html` | Reservation service Swagger UI |
| `http://localhost:8084/swagger-ui.html` | Notification service Swagger UI |
| `http://localhost:8085/swagger-ui.html` | Analytics service Swagger UI |

The `local` profile uses in-memory H2 databases, disables RabbitMQ auto-configuration, and selects a logging event publisher. Data is lost when services stop. Analytics and notification dev-event endpoints are enabled only in this profile. Submit a sample event directly to `http://localhost:8085/api/analytics/internal/dev/events`; the gateway intentionally blocks internal endpoints. For example:

```bash
curl -i -X POST http://localhost:8085/api/analytics/internal/dev/events \
  -H 'Content-Type: application/json' \
  -d '{"eventId":"11111111-1111-4111-8111-111111111111","type":"ReservationCollected","occurredAt":"2025-01-01T12:00:00Z","payload":{"reservationId":"22222222-2222-4222-8222-222222222222","offerId":"33333333-3333-4333-8333-333333333333","customerId":"44444444-4444-4444-8444-444444444444","restaurantId":"55555555-5555-4555-8555-555555555555","restaurantName":"Example Kitchen","quantity":2}}'
```

The smoke test injects a local analytics event and checks the resulting admin summary.

## Run with Docker

Copy the development environment template, replace its passwords and signing key before use beyond a private development machine, then build and start the full stack:

```bash
cp .env.example .env
docker compose up --build
```

PowerShell equivalent:

```powershell
Copy-Item .env.example .env
docker compose up --build
```

The Compose stack contains nine containers: PostgreSQL, RabbitMQ, Eureka, the gateway, and five business services. PostgreSQL databases are initialized from `infra/postgres/init.sql` and persisted in a named volume. RabbitMQ handles the event flow. Use `docker compose ps` to check health and `docker compose down` to stop the stack without removing the database volume. Do not use the development `.env` defaults for a public deployment.

Run the end-to-end smoke test against the running gateway:

```bash
./scripts/smoke-test.sh
```

```powershell
.\scripts\smoke-test.ps1
```

The test registers a restaurant and customer, creates and lists an offer, reserves and collects it, checks stock and reservation status, and verifies analytics. For Docker, analytics is verified from the RabbitMQ event flow. Business service and database ports are not published to the host by default.

If you changed the seeded admin credentials in `.env`, set matching `ADMIN_EMAIL` and `ADMIN_PASSWORD` values in the shell that runs the smoke test. For PowerShell:

```powershell
$env:ADMIN_EMAIL = 'admin@example.test'
$env:ADMIN_PASSWORD = 'replace-with-the-value-from-.env'
.\scripts\smoke-test.ps1
```

For Bash, prefix the command with the values from `.env`: `ADMIN_EMAIL=admin@example.test ADMIN_PASSWORD='your-value' ./scripts/smoke-test.sh`.

## API quick reference

All examples use `http://localhost:8080`. Register a restaurant and customer, then log each in to obtain a JWT. Passwords must be at least eight characters. Public registration accepts `CUSTOMER` and `RESTAURANT`; the admin account is seeded from `ADMIN_EMAIL` and `ADMIN_PASSWORD`.

**curl**

```bash
BASE=http://localhost:8080

# Register and log in a restaurant.
curl -sS -X POST "$BASE/api/auth/register" -H 'Content-Type: application/json' \
  -d '{"name":"Example Restaurant","email":"restaurant@example.test","password":"RestaurantPass123!","role":"RESTAURANT","city":"Pune","restaurantName":"Example Kitchen","address":"1 Test Street"}'
curl -sS -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"restaurant@example.test","password":"RestaurantPass123!"}'
# Copy the returned token to RESTAURANT_TOKEN.

# Register and log in a customer, then copy the returned token to CUSTOMER_TOKEN.
curl -sS -X POST "$BASE/api/auth/register" -H 'Content-Type: application/json' \
  -d '{"name":"Example Customer","email":"customer@example.test","password":"CustomerPass123!","role":"CUSTOMER","city":"Pune"}'
curl -sS -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"customer@example.test","password":"CustomerPass123!"}'

# Create an offer as the restaurant and copy its returned id to OFFER_ID.
curl -sS -X POST "$BASE/api/offers" -H "Authorization: Bearer $RESTAURANT_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"title":"Surplus meal","description":"Available for pickup","originalPrice":12.50,"discountedPrice":5.00,"quantityAvailable":5,"pickupStart":"2099-12-30T12:00:00","pickupEnd":"2099-12-30T18:00:00","city":"Pune","latitude":18.5204,"longitude":73.8567}'

# Public offer search; reserve as the customer. Copy the reservation id and pickupCode.
curl -sS "$BASE/api/offers?city=Pune"
curl -sS -X POST "$BASE/api/reservations" -H "Authorization: Bearer $CUSTOMER_TOKEN" \
  -H 'Content-Type: application/json' -d "{\"offerId\":\"$OFFER_ID\",\"quantity\":1}"

# Collect as the restaurant using the pickupCode returned by the reservation.
curl -sS -X POST "$BASE/api/reservations/$RESERVATION_ID/collect" \
  -H "Authorization: Bearer $RESTAURANT_TOKEN" -H 'Content-Type: application/json' \
  -d "{\"pickupCode\":\"$PICKUP_CODE\"}"
```

**PowerShell**

```powershell
$base = 'http://localhost:8080'
$restaurantEmail = "restaurant-$([guid]::NewGuid())@example.test"
$customerEmail = "customer-$([guid]::NewGuid())@example.test"

$restaurant = Invoke-RestMethod -Method Post -Uri "$base/api/auth/register" `
  -ContentType 'application/json' -Body (@{
    name = 'Example Restaurant'; email = $restaurantEmail; password = 'RestaurantPass123!'
    role = 'RESTAURANT'; city = 'Pune'; restaurantName = 'Example Kitchen'; address = '1 Test Street'
  } | ConvertTo-Json)
$customer = Invoke-RestMethod -Method Post -Uri "$base/api/auth/register" `
  -ContentType 'application/json' -Body (@{
    name = 'Example Customer'; email = $customerEmail; password = 'CustomerPass123!'
    role = 'CUSTOMER'; city = 'Pune'
  } | ConvertTo-Json)

$restaurantLogin = Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" `
  -ContentType 'application/json' -Body (@{ email = $restaurantEmail; password = 'RestaurantPass123!' } | ConvertTo-Json)
$customerLogin = Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" `
  -ContentType 'application/json' -Body (@{ email = $customerEmail; password = 'CustomerPass123!' } | ConvertTo-Json)
$restaurantHeaders = @{ Authorization = "Bearer $($restaurantLogin.token)" }
$customerHeaders = @{ Authorization = "Bearer $($customerLogin.token)" }

$offer = Invoke-RestMethod -Method Post -Uri "$base/api/offers" -Headers $restaurantHeaders `
  -ContentType 'application/json' -Body (@{
    title = 'Surplus meal'; description = 'Available for pickup'; originalPrice = 12.50
    discountedPrice = 5.00; quantityAvailable = 5; pickupStart = '2099-12-30T12:00:00'
    pickupEnd = '2099-12-30T18:00:00'; city = 'Pune'; latitude = 18.5204; longitude = 73.8567
  } | ConvertTo-Json)
$offers = Invoke-RestMethod -Method Get -Uri "$base/api/offers?city=Pune"
$reservation = Invoke-RestMethod -Method Post -Uri "$base/api/reservations" -Headers $customerHeaders `
  -ContentType 'application/json' -Body (@{ offerId = $offer.id; quantity = 1 } | ConvertTo-Json)
$collected = Invoke-RestMethod -Method Post -Uri "$base/api/reservations/$($reservation.id)/collect" `
  -Headers $restaurantHeaders -ContentType 'application/json' `
  -Body (@{ pickupCode = $reservation.pickupCode } | ConvertTo-Json)
```

The admin analytics endpoints include `GET /api/analytics/summary`, `GET /api/analytics/daily?days=7`, and `GET /api/analytics/top-restaurants?limit=5`. Authenticate with the seeded admin account and its bearer token.

## Design decisions

- **Database per service:** Each business service owns its schema and persistence. Services do not share tables; local H2 databases mirror the separation used by the five PostgreSQL databases in Compose.
- **RabbitMQ for events:** Registration, offer, and reservation lifecycle events are asynchronous, allowing notification and analytics consumers to process them independently of the request path.
- **Resilience and compensation:** Reservation's offer lookup is retryable with bounded timeouts and a circuit breaker. Stock changes are not blindly retried; failed persistence triggers a compensating stock increment.
- **Idempotent consumers:** Analytics persists event IDs and ignores duplicates, so RabbitMQ redelivery does not double-count metrics.
- **Local `EventPublisher` abstraction:** Docker uses RabbitMQ-backed publishers and listeners. The `local` profile substitutes a logging publisher and exposes explicit development event endpoints so the full workflow can be exercised without infrastructure.
- **Local Eureka convergence:** Eureka clients refresh the registry frequently so the local stack and newly started peers become routable promptly.

## What to install later

- Java 17+ and Maven 3.9+ for local builds.
- Git to clone and update the project.
- Docker Engine and the Docker Compose v2 plugin for the container stack.
- On a VM, configure a firewall and replace every development credential and JWT signing key in `.env` before exposing the gateway.
- For a production deployment, add TLS termination, managed secrets, database backups, monitoring, and an external email/push provider; these are outside this lab implementation.
