# Build progress

- Step 1: Complete — parent POM, ignore rules, environment template, and PostgreSQL initialization. Verified with `mvn -q clean package -DskipTests`.
- Step 2: Complete — Eureka discovery server. Verified with `mvn -q clean package -DskipTests`.
- Step 3: Complete — reactive API gateway, JWT validation, request-header sanitization, internal path blocking, routing, and CORS. Verified with `mvn -q clean package -DskipTests`.
- Step 4: Complete — user registration, login, JWT issuance, profile APIs, admin seeding, and local H2 configuration. Verified with `mvn -q clean package -DskipTests`.
- Step 5: Complete — offer lifecycle, search, authorization, expiry, and optimistic-lock stock updates with bounded retries. Verified with `mvn -q clean package -DskipTests`.
- Step 6: Complete — reservation flow, Feign integration, circuit breaker configuration, GET-only retries, bounded timeouts, and saga compensation. Verified with `mvn -q clean package -DskipTests`.
- Step 7: Complete — profile-specific publishers, after-commit user/offer events, reservation events, RabbitMQ topology and listeners, notification APIs, analytics/idempotency, and local dev event endpoints. Verified with `mvn -q clean package -DskipTests`.
- Step 8: Complete — JUnit 5/Mockito coverage for offer stock/expiry, JWT claims, gateway identity-header stripping, reservation compensation/fallback, and analytics idempotency. Verified with `mvn -q test`.
- Step 9: Complete — multi-stage Dockerfiles, Compose services, persistent PostgreSQL, RabbitMQ, health checks, and internal-only business ports. Verified with `mvn -q clean package -DskipTests`.
- Step 10: Complete — PowerShell and Bash local-run and end-to-end smoke-test scripts. Verified with PowerShell parser checks, `bash -n`, and `mvn -q clean package -DskipTests`.
- Step 11: Complete — local service startup, health and gateway-discovery readiness, IP-based local Eureka registration, and five-second registry refresh. Verified with `mvn -q clean package -DskipTests`, all seven local health endpoints, five Eureka business-service registrations, and both PowerShell and Bash smoke tests.
- Step 12: Complete — architecture, communication, API, local/Docker usage, and Ubuntu VM deployment documentation. Reviewed with `git diff --check`.
- Step 13: Complete — Docker Compose build and fourteen-container startup. Verified all containers healthy, five business services registered with Eureka, five PostgreSQL databases initialized, RabbitMQ consumers connected and processing events, notifications and analytics persisted, both Docker smoke-test scripts passed, and `mvn -q test` passed.
- Step 14: Complete — Minikube manifests and Windows/Linux setup scripts for the microservices, frontend, RabbitMQ, and five persistent PostgreSQL databases. Kustomize rendering and script syntax were checked; a live Minikube rollout has not been verified because Minikube is not installed in the current environment.
