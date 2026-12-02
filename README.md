# Food Rescue Marketplace

A full-stack marketplace for restaurants to publish surplus food and for customers to find, reserve, and collect it. This repository contains a React frontend and seven Spring Boot services, with service discovery, JWT-authenticated API routing, separate databases per business service, and asynchronous event processing.

## Contents

- [Overview](#overview)
- [Features](#features)
- [Technology stack](#technology-stack)
- [Project structure](#project-structure)
- [Quick start](#quick-start)
- [Build and test](#build-and-test)
- [Architecture and services](#architecture)
- [Communication and events](#synchronous-and-asynchronous-communication)
- [Run locally without Docker](#run-locally-without-docker)
- [Run with Docker Compose](#run-with-docker)
- [Connect pgAdmin](#connect-pgadmin-to-the-compose-postgresql-database)
- [API quick reference](#api-quick-reference)
- [Design decisions](#design-decisions)
- [Run on Minikube](#run-on-minikube)
- [Production readiness](#production-readiness)

## Overview

The application supports the core surplus-food marketplace workflow: restaurant and customer accounts, offer publishing and discovery, reservations, and pickup collection. Supporting services handle notifications and analytics. The system can be run as a containerized stack with PostgreSQL and RabbitMQ, or locally with in-memory databases for development.

## Features

- Role-based customer, restaurant, and administrator workflows.
- Offer publishing, search, expiry handling, and concurrency-safe stock updates.
- Reservation, pickup-code collection, and compensating stock updates on failures.
- JWT authentication and gateway-enforced routing and request identity handling.
- Event-driven notification and analytics processing with duplicate-event protection.
- Separate data stores per business service, with persistent volumes in Docker Compose.

## Technology stack

| Area | Technologies |
|---|---|
| Frontend | React, TypeScript, Vite, Nginx |
| Backend | Java 17, Spring Boot, Spring Cloud Gateway, Eureka, OpenFeign |
| Data and messaging | PostgreSQL, H2 (local profile), RabbitMQ |
| Build and deployment | Maven, Docker, Docker Compose, Kubernetes/Minikube |

## Project structure

| Path | Contents |
|---|---|
| `frontend/` | React web client |
| `api-gateway/` | API routing and JWT validation |
| `discovery-server/` | Eureka service registry |
| `user-service/` | Registration, authentication, and profiles |
| `offer-service/` | Offer publishing, search, and stock management |
| `reservation-service/` | Reservation and collection workflow |
| `notification-service/` | Event-driven notifications |
| `analytics-service/` | Event processing and analytics APIs |
| `docker-compose.yml` | Local container stack |
| `k8s/minikube/` | Minikube deployment manifests |
| `scripts/` | Local startup, deployment, and smoke-test scripts |

## Quick start

The containerized setup runs the integrated stack. Docker Engine and Docker Compose v2 are required. From the repository root, copy the environment template and start the services:

```powershell
Copy-Item .env.example .env
docker compose up --build
```

On Linux or macOS:

```bash
cp .env.example .env
docker compose up --build
```

The frontend is served at `http://localhost:3000` and the API gateway at `http://localhost:8080`. See [Run with Docker Compose](#run-with-docker) for details, pgAdmin connection settings, and smoke tests.

`.env.example` contains local development defaults, not private or production credentials. `.env` is ignored by Git; do not commit real secrets.

## Build and test

Run the backend tests and package the Maven modules from the repository root:

```bash
mvn verify
```

Build and type-check the frontend:

```bash
npm --prefix frontend ci
npm --prefix frontend run build
```

For an end-to-end check of the running stack, use `./scripts/smoke-test.sh` on Linux/macOS or `.\scripts\smoke-test.ps1` in PowerShell.

## Architecture

```mermaid
flowchart LR
    Clients[Customers and restaurants] --> FE[React frontend :3000]
    FE -->|same-origin /api proxy| GW[API Gateway :8080]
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
| Frontend | 3000 | — | React marketplace for sign-in, offer search, publishing, reservations, and pickup |
| Discovery server | 8761 | — | Eureka registry and dashboard |
| API gateway | 8080 | — | Routes requests, validates JWTs, strips client-supplied identity headers, blocks `/internal/` paths |
| User service | 8081 | `user_db` | Registration, login, JWT issuance, profiles, and seeded admin |
| Offer service | 8082 | `offer_db` | Restaurant offer lifecycle, search, expiry, and concurrency-safe stock updates |
| Reservation service | 8083 | `reservation_db` | Reservations, pickup codes, collection, Feign calls, and stock compensation |
| Notification service | 8084 | `notification_db` | Event-driven notifications and user subscriptions |
| Analytics service | 8085 | `analytics_db` | Event ingestion, idempotent processing, and aggregate queries |

The database column describes the Compose deployment. Each business service has its own PostgreSQL container, database, and persistent volume. The local profile uses a separate in-memory H2 database for each business service. Compose publishes the frontend, gateway, Eureka dashboard, and RabbitMQ management UI. PostgreSQL ports are published on loopback only for local pgAdmin access; business service ports and RabbitMQ's AMQP port remain on the internal Compose network.

### Synchronous and asynchronous communication

- **Synchronous:** Clients call business APIs through the gateway. Reservation service uses OpenFeign to read an offer and decrement or restore its stock. Offer reads use bounded retry; stock mutations are not retried. Resilience4j circuit breaking and a compensation path protect reservations when the offer call or reservation persistence fails.
- **Asynchronous:** User registration, offer creation, and reservation confirmation, cancellation, and collection emit events. In Compose, publishers send events to RabbitMQ; notification and analytics services consume them. Both consumers record processed event IDs so redelivery does not duplicate notifications or analytics updates.

| Routing key | Event type |
|---|---|
| `user.registered` | `UserRegistered` |
| `offer.created` | `OfferCreated` |
| `reservation.confirmed` | `ReservationConfirmed` |
| `reservation.cancelled` | `ReservationCancelled` |
| `reservation.collected` | `ReservationCollected` |

## Run locally without Docker

Prerequisites: Java 17 or newer, Maven 3.9 or newer, and `curl` on `PATH`. Node.js 22.12 or newer and npm are needed only to run the frontend in Vite development mode. Git is needed to clone the project. The scripts build the project, start the discovery server first, then start the gateway and five business services with the `local` profile.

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

Both scripts wait for the gateway to reach the reservation service through Eureka, then print service health and URLs. In the `local` profile, services bind to `127.0.0.1` and advertise that loopback address through Eureka, so these development ports are not exposed to the local network. Logs and process IDs are written beneath the operating system's temporary directory in `food-rescue-local`.

| URL | Purpose |
|---|---|
| `http://localhost:3000` | React frontend in Docker Compose |
| `http://localhost:5173` | Vite frontend during local development |
| `http://localhost:8080` | API gateway |
| `http://localhost:8761` | Eureka dashboard |
| `http://localhost:8081/swagger-ui.html` | User service Swagger UI |
| `http://localhost:8082/swagger-ui.html` | Offer service Swagger UI |
| `http://localhost:8083/swagger-ui.html` | Reservation service Swagger UI |
| `http://localhost:8084/swagger-ui.html` | Notification service Swagger UI |
| `http://localhost:8085/swagger-ui.html` | Analytics service Swagger UI |

To run the frontend from source, start the local backend with the PowerShell or Bash script above, then use a second terminal:

```powershell
npm --prefix frontend ci
npm --prefix frontend run dev
```

```bash
npm --prefix frontend ci
npm --prefix frontend run dev
```

Vite proxies `/api` requests to `http://localhost:8080`. In Docker, Nginx serves the same static frontend and proxies `/api` to the gateway on the Compose network. The browser never connects directly to PostgreSQL; credentials and database access stay in the backend services.

The `local` profile uses in-memory H2 databases, disables RabbitMQ auto-configuration, and selects a logging event publisher. Data is lost when services stop. Analytics and notification dev-event endpoints are enabled only in this profile. Submit a sample event directly to `http://localhost:8085/api/analytics/internal/dev/events`; the gateway intentionally blocks internal endpoints. For example:

```bash
curl -i -X POST http://localhost:8085/api/analytics/internal/dev/events \
  -H 'Content-Type: application/json' \
  -d '{"eventId":"11111111-1111-4111-8111-111111111111","type":"ReservationCollected","occurredAt":"2025-01-01T12:00:00Z","payload":{"reservationId":"22222222-2222-4222-8222-222222222222","offerId":"33333333-3333-4333-8333-333333333333","customerId":"44444444-4444-4444-8444-444444444444","restaurantId":"55555555-5555-4555-8555-555555555555","restaurantName":"Example Kitchen","quantity":2}}'
```

The smoke test injects a local analytics event and checks the resulting admin summary.

## Run with Docker

From the repository root (clone [food_surplus-](https://github.com/3015pavan/food_surplus-.git) first if needed), copy the development environment template, replace its passwords and signing key before use beyond a private development machine, then build and start the full stack:

```bash
cp .env.example .env
docker compose up --build
```

PowerShell equivalent:

```powershell
Copy-Item .env.example .env
docker compose up --build
```

The Compose stack contains fourteen containers: five isolated PostgreSQL instances, RabbitMQ, Eureka, the gateway, five business services, and the frontend. Each PostgreSQL instance has its own database and named volume. RabbitMQ handles the event flow. Use `docker compose ps` to check health and `docker compose down` to stop the stack without removing the database volumes. Do not use the development `.env` defaults for a public deployment.

If upgrading from the earlier Compose setup with a single `postgres` container, its `postgres_data` volume is retained but is not mounted by this layout. Back up the existing service databases and restore them into the new PostgreSQL instances before switching the running services if you need to preserve that data; the new service volumes otherwise initialize empty.

Run the end-to-end smoke test against the running gateway:

```bash
./scripts/smoke-test.sh
```

```powershell
.\scripts\smoke-test.ps1
```

The test registers a restaurant and customer, creates and lists an offer, reserves and collects it, checks stock and reservation status, and verifies analytics. For Docker, analytics is verified from the RabbitMQ event flow. Business service ports are not published to the host by default.

### Connect pgAdmin to the Compose PostgreSQL database

Each Compose PostgreSQL instance listens on its own loopback port for local database tools. In pgAdmin, register five servers using host `127.0.0.1`, username `POSTGRES_USER`, and `POSTGRES_PASSWORD` from `.env` (the development defaults are in `.env.example`). Use each database below as the maintenance database:

| Service | Port | Database |
|---|---:|---|
| User | 5432 | `user_db` |
| Offer | 5433 | `offer_db` |
| Reservation | 5434 | `reservation_db` |
| Notification | 5435 | `notification_db` |
| Analytics | 5436 | `analytics_db` |

Set each corresponding `*_DB_HOST_PORT` in `.env` if a port is already occupied. The mappings are loopback-only and must not be opened in a public firewall.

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

# Paste the token values returned by the two login requests:
RESTAURANT_TOKEN='<restaurant token>'
CUSTOMER_TOKEN='<customer token>'

# Create an offer as the restaurant, then paste its returned id:
curl -sS -X POST "$BASE/api/offers" -H "Authorization: Bearer $RESTAURANT_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"title":"Surplus meal","description":"Available for pickup","originalPrice":12.50,"discountedPrice":5.00,"quantityAvailable":5,"pickupStart":"2099-12-30T12:00:00","pickupEnd":"2099-12-30T18:00:00","city":"Pune","latitude":18.5204,"longitude":73.8567}'
OFFER_ID='<offer id>'

# Public offer search; reserve as the customer. Paste the returned reservation id and pickupCode:
curl -sS "$BASE/api/offers?city=Pune"
curl -sS -X POST "$BASE/api/reservations" -H "Authorization: Bearer $CUSTOMER_TOKEN" \
  -H 'Content-Type: application/json' -d "{\"offerId\":\"$OFFER_ID\",\"quantity\":1}"
RESERVATION_ID='<reservation id>'
PICKUP_CODE='<six-digit pickup code>'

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
if (-not ($offers.content | Where-Object { $_.id -eq $offer.id })) {
  throw 'The newly created offer was not returned by the public offer listing.'
}
$reservation = Invoke-RestMethod -Method Post -Uri "$base/api/reservations" -Headers $customerHeaders `
  -ContentType 'application/json' -Body (@{ offerId = $offer.id; quantity = 1 } | ConvertTo-Json)
$collected = Invoke-RestMethod -Method Post -Uri "$base/api/reservations/$($reservation.id)/collect" `
  -Headers $restaurantHeaders -ContentType 'application/json' `
  -Body (@{ pickupCode = $reservation.pickupCode } | ConvertTo-Json)
$remainingOffer = Invoke-RestMethod -Method Get -Uri "$base/api/offers/$($offer.id)"
[pscustomobject]@{
  OfferId = $offer.id
  RemainingStock = $remainingOffer.quantityAvailable
  ReservationId = $reservation.id
  PickupCode = $reservation.pickupCode
  Status = $collected.status
}
```

The admin analytics endpoints include `GET /api/analytics/summary`, `GET /api/analytics/daily?days=7`, and `GET /api/analytics/top-restaurants?limit=5`. Authenticate with the seeded admin account and send its token as `Authorization: Bearer <token>`. Restaurant accounts can use `GET /api/analytics/restaurant/me` for their own statistics.

## Design decisions

- **Database per service:** Each business service has a separate PostgreSQL container, database, and persistent volume in Compose and Minikube. Local H2 databases mirror this separation; services do not share tables or database instances.
- **RabbitMQ for events:** Registration, offer, and reservation lifecycle events are asynchronous, allowing notification and analytics consumers to process them independently of the request path.
- **Resilience and compensation:** Reservation's offer lookup is retryable with bounded timeouts and a circuit breaker. Stock changes are not blindly retried; failed persistence triggers a compensating stock increment.
- **Idempotent consumers:** Analytics and notification services persist event IDs and ignore duplicates, so RabbitMQ redelivery does not double-count metrics or create duplicate notifications.
- **Local `EventPublisher` abstraction:** Docker uses RabbitMQ-backed publishers and listeners. The `local` profile substitutes a logging publisher and exposes explicit development event endpoints so the full workflow can be exercised without infrastructure.
- **Local Eureka convergence:** Eureka clients refresh the registry frequently so the local stack and newly started peers become routable promptly.

## Production readiness

The included Compose and Minikube configurations support development and evaluation; they are not a hardened production deployment. Before any public deployment, replace all sample credentials and signing keys, configure TLS and managed secret storage, establish database backups and monitoring, and review access to operational dashboards. The notification service currently processes application events; integrate and configure an external delivery provider if notifications must reach users outside the application.

## Run on Minikube

Prerequisites: Docker Desktop, Minikube, `kubectl`, and at least 4 GiB allocated to Minikube for five PostgreSQL instances and the application pods. A host JDK is not required; the service images build with the Maven/JDK Docker build stage. Set `.env` values before deployment; `scripts/minikube-up.ps1` (Windows) and `scripts/minikube-up.sh` (Linux/macOS) build the service images into Minikube, create the runtime Kubernetes Secret from `.env` or environment variables, and apply the manifests under `k8s/minikube/`. Set `MINIKUBE_MEMORY` and `MINIKUBE_CPUS` to override the defaults of 4096 MiB and 4 CPUs.

```powershell
.\scripts\minikube-up.ps1
minikube service api-gateway -n foodrescue --url
minikube service frontend -n foodrescue --url
```

```bash
bash ./scripts/minikube-up.sh
minikube service api-gateway -n foodrescue --url
minikube service frontend -n foodrescue --url
```

The API gateway is exposed as NodePort `30080` and the frontend as NodePort `30000`. PostgreSQL and RabbitMQ remain internal to the cluster. `kubectl get pods,services -n foodrescue` shows workload status. The setup scripts use development defaults only; Kubernetes Secrets are not a production secret-management system.

The smoke-test scripts expect the gateway at `http://localhost:8080`. For Minikube, keep this port-forward running in one terminal, then run the smoke test in another:

```bash
kubectl port-forward -n foodrescue service/api-gateway 8080:8080
./scripts/smoke-test.sh
```

```powershell
kubectl port-forward -n foodrescue service/api-gateway 8080:8080
.\scripts\smoke-test.ps1
```

The manifests and setup scripts are provided for Minikube, but a live cluster rollout has not yet been verified. Run the setup script and smoke test in a Minikube environment before relying on this deployment.
