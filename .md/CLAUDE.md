# Food Rescue Marketplace: Microservices Lab Project

> This file is the single source of truth. Read it fully at the start of every session and follow it exactly.
> If something is ambiguous, choose the simplest option that satisfies this spec and record the choice in README.md under "Design decisions".

---

## 0. Environment status and phases (READ FIRST)

The developer machine currently has **Java 17+ and Maven only**. It does **NOT** have Docker, PostgreSQL, RabbitMQ, or git installed yet.

The work is therefore split into two phases:

**PHASE 1 (now): build and verify everything locally without any infrastructure.**
- Write ALL code and ALL deployment files (Dockerfiles, docker-compose.yml, init.sql, DEPLOY.md, etc.) completely, as if they will be used later.
- Verify only with Maven and by running the services locally with the `local` Spring profile (H2 in-memory database, no RabbitMQ).
- Do NOT run `git`, `docker`, or `docker compose`. Do NOT try to install anything. Do NOT create commits.

**PHASE 2 (later, only when the developer says Docker/git are installed):** `git init`, commit, run `docker compose up --build`, run the smoke test, fix failures.

Detect the OS shell you are running in (Windows PowerShell/CMD or Linux/macOS bash) and use compatible commands. Provide both `.sh` and `.ps1` variants for any helper scripts. Never assume bash only.

---

## 1. Project summary

A surplus-food rescue platform. Restaurants post end-of-day meals at a discount. Customers discover nearby offers, reserve them, and collect them using a pickup code. Every collected reservation counts as food rescued, and the platform reports meals rescued and estimated CO2 saved.

University **Microservices Laboratory** project for a team of 2. It must demonstrate:
- Multiple independently deployable services combined into one system
- Synchronous communication (OpenFeign) and asynchronous communication (RabbitMQ)
- Service discovery, API gateway, centralized JWT authentication, resilience patterns
- Database per service
- Containerization (Docker) and hosted deployment (Docker Compose on a VM)

---

## 2. Tech stack (fixed, do not substitute)

| Concern | Choice |
|---|---|
| Language | Java 17 (`maven.compiler.release=17`; must also compile on newer installed JDKs) |
| Framework | Spring Boot 3.3.x |
| Spring Cloud | 2023.0.x BOM (compatible with Boot 3.3.x; if the build complains, fix the BOM pairing) |
| Build | Maven multi-module (parent POM + one module per service) |
| Gateway | Spring Cloud Gateway (reactive; no `spring-boot-starter-web` in this module) |
| Discovery | Spring Cloud Netflix Eureka |
| Sync calls | Spring Cloud OpenFeign + Spring Cloud CircuitBreaker (Resilience4j) |
| Messaging | RabbitMQ via Spring AMQP (topic exchange, JSON) |
| Database (Docker) | PostgreSQL 16, one database per service |
| Database (local profile) | H2 in-memory in PostgreSQL mode |
| ORM | Spring Data JPA, `ddl-auto=update` |
| Auth | JWT HS256 (jjwt 0.12.x), BCrypt |
| API docs | springdoc-openapi (`springdoc-openapi-starter-webmvc-ui`) on every business service |
| Observability | Spring Boot Actuator (`health`, `info`) on every service |
| Boilerplate | Lombok allowed (use a version compatible with the installed JDK, 1.18.34 or newer) |
| Tests | JUnit 5 + Mockito only (no Spring context needing a DB or broker) |

---

## 3. Repository layout

```
food-rescue/
├── CLAUDE.md
├── README.md
├── DEPLOY.md
├── pom.xml                       # parent POM (packaging pom, dependencyManagement, modules)
├── docker-compose.yml
├── .env.example
├── .gitignore
├── infra/postgres/init.sql       # creates the 5 databases
├── scripts/
│   ├── run-local.sh              # starts all services with the local profile
│   ├── run-local.ps1             # same for Windows PowerShell
│   ├── smoke-test.sh             # end-to-end curl test
│   └── smoke-test.ps1            # same for Windows PowerShell
├── discovery-server/
├── api-gateway/
├── user-service/
├── offer-service/
├── reservation-service/
├── notification-service/
└── analytics-service/
```

Each module has its own `pom.xml`, `Dockerfile`, `src/main/resources/application.yml`, `application-local.yml` (business services), and the package layout `com.foodrescue.<service>` with subpackages `controller`, `service`, `repository`, `model`, `dto`, `config`, `event`, `client`, `exception` where relevant.

**No shared library module.** Services stay independent. Event DTOs are duplicated in each service that needs them.

---

## 4. Services and ports

| Service | Port | Database (Docker) | Role |
|---|---|---|---|
| discovery-server | 8761 | none | Eureka registry |
| api-gateway | 8080 | none | Public entry, JWT validation, routing |
| user-service | 8081 | `user_db` | Registration, login, JWT issuing |
| offer-service | 8082 | `offer_db` | Surplus meal offers and search |
| reservation-service | 8083 | `reservation_db` | Reservations, stock handling via Feign |
| notification-service | 8084 | `notification_db` | Event consumer, notification API |
| analytics-service | 8085 | `analytics_db` | Event consumer, impact statistics |

Infrastructure containers (Docker only): `postgres` (5432), `rabbitmq` (5672 AMQP, 15672 management UI).

Every service registers with Eureka under its lowercase `spring.application.name` from the table.

---

## 5. Roles and authentication

Roles: `CUSTOMER`, `RESTAURANT`, `ADMIN`.

- JWT signed with HS256 using env var `JWT_SECRET` (min 32 chars; default a clearly-labelled dev value in `application.yml`). Expiry from `JWT_EXPIRATION_MS` (default 86400000).
- Claims: `sub` = userId (UUID string), `email`, `role`, `name`.
- **user-service** issues tokens at login. It uses Spring Security configured stateless with `permitAll` (the gateway enforces auth) plus a BCrypt `PasswordEncoder`.
- **api-gateway** validates the token with a `GlobalFilter` (using jjwt only, no Spring Security) on every route except public ones, then forwards with headers `X-User-Id`, `X-User-Role`, `X-User-Name`. It first **strips any client-supplied** `X-User-*` headers.
- Downstream business services have **no Spring Security**. They read the `X-User-*` headers and enforce roles in code via a small helper (`CurrentUser`), returning 403 on mismatch and 401 if headers are missing where authentication is required.
- Public routes (no token): `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/offers` and `GET /api/offers/{id}` (browse; not `/mine`), Swagger/OpenAPI paths, Actuator health.

---

## 6. Gateway routes

| Path prefix | Target |
|---|---|
| `/api/auth/**`, `/api/users/**` | `lb://user-service` |
| `/api/offers/**` | `lb://offer-service` |
| `/api/reservations/**` | `lb://reservation-service` |
| `/api/notifications/**` | `lb://notification-service` |
| `/api/analytics/**` | `lb://analytics-service` |

- Global CORS allowing all origins (lab use).
- Any path containing `/internal/` is **blocked at the gateway with 403**, so internal endpoints are service-to-service only.
- Swagger: either route each service's `/v3/api-docs` and `swagger-ui` through the gateway under `/<service-name>/...` or document direct URLs (`http://localhost:808x/swagger-ui.html`) in the README. Pick one and document it.

---

## 7. Service specifications

### 7.1 discovery-server
Eureka server on 8761. `register-with-eureka=false`, `fetch-registry=false`.

### 7.2 api-gateway
Routes from section 6, JWT `GlobalFilter` from section 5, internal-path block, CORS.

### 7.3 user-service
**Entity `User`:** id (UUID), name, email (unique), passwordHash, role (enum), city, restaurantName (nullable), address (nullable), createdAt.

**Endpoints**
- `POST /api/auth/register`: body {name, email, password, role (CUSTOMER or RESTAURANT only), city, restaurantName?, address?}. Validated. RESTAURANT requires restaurantName. Returns user summary (never the password hash).
- `POST /api/auth/login`: body {email, password}. Returns {token, tokenType, expiresIn, user}. Wrong credentials return 401.
- `GET /api/users/me`, `PUT /api/users/me` (name, city, restaurantName, address).
- `GET /api/users/internal/{id}`: internal lookup.

**Publishes:** `UserRegistered`.
Seed an `ADMIN` user at startup if none exists (env `ADMIN_EMAIL`, `ADMIN_PASSWORD`, with dev defaults).

### 7.4 offer-service
**Entity `Offer`:** id (UUID), restaurantId (UUID), restaurantName, title, description, originalPrice, discountedPrice (BigDecimal), quantityAvailable (int), pickupStart, pickupEnd (LocalDateTime), city, latitude, longitude (double), status (`ACTIVE`, `SOLD_OUT`, `EXPIRED`, `CANCELLED`), createdAt, `@Version` for optimistic locking.

**Endpoints**
- `POST /api/offers`: RESTAURANT only. restaurantId from `X-User-Id`, restaurantName from `X-User-Name`. Validates discountedPrice < originalPrice, quantity > 0, pickupEnd after pickupStart. Publishes `OfferCreated`.
- `GET /api/offers`: public. Params `city`, `lat`, `lng`, `radiusKm`, `status` (default ACTIVE), `page`, `size`. With `lat/lng/radiusKm`, filter and sort by Haversine distance (nearest first). Paged response.
- `GET /api/offers/{id}`: public.
- `PUT /api/offers/{id}`, `DELETE /api/offers/{id}` (sets CANCELLED): owner RESTAURANT only.
- `GET /api/offers/mine`: RESTAURANT only.
- `POST /api/offers/internal/{id}/decrement?quantity=n`: atomically reduce stock; 409 if insufficient stock, not ACTIVE, or pickup window ended; set `SOLD_OUT` at 0. Handle optimistic-lock conflicts with a short retry.
- `POST /api/offers/internal/{id}/increment?quantity=n`: restore stock; `SOLD_OUT` returns to `ACTIVE` if still within window.

**Scheduled job:** every minute mark ACTIVE offers with `pickupEnd` in the past as `EXPIRED` (`@EnableScheduling`).

### 7.5 reservation-service
**Entity `Reservation`:** id (UUID), offerId, customerId, customerName, restaurantId, restaurantName, offerTitle, quantity, totalPrice, status (`CONFIRMED`, `COLLECTED`, `CANCELLED`), pickupCode (6 digits), createdAt, updatedAt.

**Feign client `OfferClient`** (service name `offer-service`): get offer, decrement, increment. Enable `spring.cloud.openfeign.circuitbreaker.enabled=true`, use a `fallbackFactory` that throws a clean 503 error ("Offer service temporarily unavailable, please try again"). Configure Resilience4j circuit breaker, retry, and timeouts in `application.yml`. Do not retry non-idempotent calls blindly: retry only on connection failures/timeouts for GET; for decrement use circuit breaker plus timeout only.

**Endpoints**
- `POST /api/reservations`: CUSTOMER only. Body {offerId, quantity}. Flow: fetch offer, verify ACTIVE, call decrement, save reservation with random 6-digit pickup code, publish `ReservationConfirmed`. If saving fails after a successful decrement, call increment (saga compensation).
- `GET /api/reservations/mine` (CUSTOMER), `GET /api/reservations/restaurant` (RESTAURANT, own restaurantId).
- `POST /api/reservations/{id}/cancel`: owner CUSTOMER, only if CONFIRMED. Calls increment, sets CANCELLED, publishes `ReservationCancelled`.
- `POST /api/reservations/{id}/collect`: owner RESTAURANT. Body {pickupCode}. Wrong code returns 400. Sets COLLECTED, publishes `ReservationCollected`.

### 7.6 notification-service
No Feign. Event consumer plus read API.

**Entities:** `Notification` (id, userId, type, title, message, read, createdAt); `Subscriber` (userId, email, name, role, city).

**Consumes**
- `UserRegistered`: upsert Subscriber.
- `OfferCreated`: Notification for every CUSTOMER Subscriber in the same city.
- `ReservationConfirmed`: notify customer (with pickup code) and restaurant.
- `ReservationCancelled`: notify restaurant.
- `ReservationCollected`: notify customer ("Thanks for rescuing food!").

Delivery: save to DB and log `[EMAIL-SIMULATION] to=... subject=...`.

**Endpoints:** `GET /api/notifications/mine` (paged, newest first), `POST /api/notifications/{id}/read`, `PUT /api/notifications/subscription` (update city).

### 7.7 analytics-service
No Feign. Event consumer plus read API.

**Entities:** `RestaurantStats` (restaurantId, restaurantName, offersCreated, mealsReserved, mealsCollected); `DailyStats` (date, offersCreated, mealsReserved, mealsCollected, mealsCancelled); `ProcessedEvent` (eventId) for **idempotency**: skip events already processed.

`co2SavedKg = mealsCollected * CO2_PER_MEAL_KG` (env, default 2.5).

**Endpoints** (ADMIN, or RESTAURANT for its own): `GET /api/analytics/summary` (ADMIN), `GET /api/analytics/top-restaurants?limit=5` (ADMIN), `GET /api/analytics/daily?days=7` (ADMIN), `GET /api/analytics/restaurant/me` (RESTAURANT).

---

## 8. Messaging design

**Producer abstraction (required so the app runs with no broker):**
- Each publishing service defines an interface `EventPublisher { void publish(String routingKey, String type, Object payload); }`.
- `RabbitEventPublisher` is active when profile `local` is NOT active (`@Profile("!local")`).
- `LoggingEventPublisher` is active under profile `local` (`@Profile("local")`): logs the full event JSON at INFO and does nothing else.
- In the `local` profile, **exclude RabbitMQ auto-configuration** (`spring.autoconfigure.exclude` for `RabbitAutoConfiguration`) and make all `@RabbitListener` consumer beans `@Profile("!local")`, so services start with no broker.
- `RabbitEventPublisher` catches exceptions and logs a warning instead of failing the request.
- Publish after the DB transaction commits (`@TransactionalEventListener(phase = AFTER_COMMIT)` or at the end of the service method).

**Broker topology (non-local):**
- Topic exchange `foodrescue.events` (durable). Routing keys: `user.registered`, `offer.created`, `reservation.confirmed`, `reservation.cancelled`, `reservation.collected`.
- Each consumer declares its own durable queue (`notification.queue`, `analytics.queue`) with bindings (`user.registered`, `offer.*`, `reservation.*` as needed).
- JSON via `Jackson2JsonMessageConverter`.
- Dead-letter exchange `foodrescue.dlx` and queue `foodrescue.dlq`; listener retry of 3 attempts before dead-lettering.

**Envelope (all events):**
```json
{ "eventId": "uuid", "type": "OfferCreated", "occurredAt": "2025-01-01T10:00:00Z", "payload": {} }
```

**Payloads**
- `UserRegistered`: userId, name, email, role, city
- `OfferCreated`: offerId, restaurantId, restaurantName, title, city, discountedPrice, quantityAvailable, pickupStart, pickupEnd
- `ReservationConfirmed`: reservationId, offerId, offerTitle, customerId, customerName, restaurantId, restaurantName, quantity, totalPrice, pickupCode
- `ReservationCancelled`: reservationId, offerId, customerId, restaurantId, quantity
- `ReservationCollected`: reservationId, offerId, customerId, restaurantId, restaurantName, quantity

**Local demo helper (only under profile `local`):** notification-service and analytics-service each expose `POST /api/<notifications|analytics>/internal/dev/events` accepting an event envelope and passing it to the same handler the RabbitMQ listener uses. This lets the developer demonstrate event handling without a broker. These endpoints must not exist outside the `local` profile.

---

## 9. Configuration profiles

- **Default `application.yml`** targets Docker Compose: hostnames `postgres`, `rabbitmq`, `discovery-server`; credentials from env vars with dev defaults.
- **`application-local.yml`** (activated with `--spring.profiles.active=local`): `localhost` Eureka (`http://localhost:8761/eureka`), H2 in-memory (`jdbc:h2:mem:<service>_db;MODE=PostgreSQL;DB_CLOSE_DELAY=-1`), H2 as a `runtime` dependency in every business service, H2 console disabled, RabbitMQ auto-config excluded, `LoggingEventPublisher` active.
- The gateway and discovery-server work the same in both profiles apart from the Eureka host (gateway needs a local profile that points to `localhost`).
- No secrets hard-coded outside clearly labelled dev defaults. Provide `.env.example`.
- Memory-friendly for a small VM: containers use `JAVA_TOOL_OPTIONS=-Xmx256m -Xms128m` (smaller for discovery/gateway).

---

## 10. Cross-cutting rules

- `@RestControllerAdvice` per service returning `{timestamp, status, error, message, path}` with proper codes (400, 401, 403, 404, 409, 503).
- `jakarta.validation` on request DTOs. Never expose entities; map to DTOs.
- Logging via SLF4J with an info line per event published/consumed.
- Clean, readable code with short comments where logic is non-obvious. The students must be able to explain all of it in a viva.

---

## 11. Docker deliverables (WRITE NOW, RUN LATER)

- Each service has a **multi-stage Dockerfile**: build stage `maven:3.9-eclipse-temurin-17`, run stage `eclipse-temurin:17-jre`. Build context is the repo root (`context: .`, `dockerfile: <service>/Dockerfile`) and builds with `mvn -pl <service> -am -DskipTests package`.
- `docker-compose.yml`: `postgres`, `rabbitmq`, `discovery-server`, `api-gateway`, and the five business services on one network. Named volume for Postgres. `restart: unless-stopped`.
- `infra/postgres/init.sql` creates `user_db`, `offer_db`, `reservation_db`, `notification_db`, `analytics_db`.
- Healthchecks: postgres (`pg_isready`), rabbitmq (`rabbitmq-diagnostics ping`), discovery-server (actuator health). Use `depends_on` with `condition: service_healthy`.
- Publish host ports only for api-gateway (8080), discovery-server (8761), rabbitmq management (15672). Keep a commented-out mapping for others.
- `.env.example` contains: `POSTGRES_USER`, `POSTGRES_PASSWORD`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION_MS`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `CO2_PER_MEAL_KG`.

---

## 12. Testing and scripts

**Unit tests** (must pass with `mvn test` and no DB/broker): offer stock rules (decrement/increment/sold-out/expired), reservation flow with mocked `OfferClient` including compensation and fallback, JWT creation/validation, gateway header stripping, analytics idempotency.

**scripts/run-local.sh and run-local.ps1:** build once (`mvn -q clean package -DskipTests`), then start discovery-server first, wait until it responds on 8761, then start the gateway and five services with `--spring.profiles.active=local` (separate background processes or windows), and print the URLs. Include a stop instruction.

**scripts/smoke-test.sh and smoke-test.ps1:** against `http://localhost:8080`: register a restaurant and a customer, log in both, restaurant creates an offer, customer lists offers, customer reserves, restaurant collects with the pickup code, then print offer stock and reservation status. Check ADMIN analytics only when events are flowing (in `local` mode skip analytics assertions and instead post a sample event to the dev endpoint, then read `/api/analytics/summary` as ADMIN). Exit non-zero on failure.

---

## 13. Documentation deliverables

**README.md:** overview; Mermaid architecture diagram; service table (port, DB, responsibility); sync vs async communication map; event list; **"Run locally without Docker"** section (prerequisites Java 17 + Maven, `run-local` script usage, URLs, Eureka dashboard, how to use the dev event endpoints); **"Run with Docker"** section (`cp .env.example .env`, `docker compose up --build`); smoke test usage; API quick reference with example curl commands (and PowerShell equivalents); Swagger URLs; "Design decisions" (database per service, why RabbitMQ, resilience patterns, saga compensation, idempotent consumers, the local profile and the EventPublisher abstraction); "What to install later" checklist.

**DEPLOY.md:** step-by-step deployment on an Ubuntu VM (Oracle Cloud Always Free or similar): install Docker and the Compose plugin, clone repo, configure `.env`, open firewall ports (8080, optionally 15672/8761), `docker compose up -d --build`, verify in Eureka, view logs, update and redeploy, low-memory tips (add swap).

---

## 14. Phase 1 build order (follow strictly)

Run `mvn -q clean package -DskipTests` after each step and fix all errors before continuing.

1. Parent POM, `.gitignore`, `.env.example`, `infra/postgres/init.sql`
2. discovery-server
3. api-gateway (routes, JWT filter, internal-path block, CORS, local profile)
4. user-service (with local profile)
5. offer-service
6. reservation-service (Feign, Resilience4j, compensation)
7. Event layer: `EventPublisher`, `RabbitEventPublisher`, `LoggingEventPublisher`, publishing from user/offer/reservation; then notification-service and analytics-service with listeners and local dev endpoints
8. Unit tests (`mvn test` must pass)
9. Dockerfiles, `docker-compose.yml` (write only, do not run)
10. `run-local` and `smoke-test` scripts (sh and ps1)
11. **Local integration run:** start all services with the local profile, wait for Eureka registrations, run the smoke test, confirm it passes, then stop all processes. Fix everything that fails.
12. README.md and DEPLOY.md

## 15. Rules for Claude Code

- Do not run git or docker. Do not install software. If Maven or Java is missing, stop and tell the developer exactly what to install.
- Do not skip any requirement, and do not add features outside this spec.
- If a Boot/Cloud version conflict appears, fix BOM versions rather than removing features.
- Never leave the build broken between steps.
- Keep a short `PROGRESS.md` file listing completed steps so work can resume after `/clear`. Update it after every step.
- At the end, print: what was built, exact local run commands, and the checklist of what to install for Phase 2.

## 16. Definition of done

**Phase 1:** `mvn clean package` and `mvn test` pass; all 7 modules start with the `local` profile; the five business services appear in Eureka; the smoke test passes through the gateway; stopping offer-service makes reservation attempts return a clean 503 (circuit-breaker fallback); every Docker, compose, and doc file is written and consistent with the code.

**Phase 2 (later):** `docker compose up --build` starts 9 healthy containers; events flow through RabbitMQ and are handled by notification and analytics services; the smoke test passes against the Docker stack.
