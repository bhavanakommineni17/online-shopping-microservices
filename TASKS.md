# Project Completion Tasks

Status: `[x]` complete, `[ ]` pending, `[!]` blocked or not verifiable in this environment.

## Initial inspection

- [x] Inventory six Maven services, their source/configuration files, starter tests, and existing screenshots.
- [x] Identify the current inter-service communication, payment, stock, routing, and environment configuration gaps.
- [x] Preserve existing screenshots and host MySQL records; live checks used this project's Compose databases and new test records.

## Step 14 — Inter-service communication

- [x] Add atomic product stock reservation and safe stock release operations.
- [x] Validate referenced users/products through Order Service Feign clients.
- [x] Use Product Service prices and calculate order totals on the server, including legacy create endpoints.
- [x] Integrate payment requests, update order status, and safely compensate payment failures.
- [x] Make payment processing idempotent and preserve reservations for ambiguous remote outcomes.
- [x] Configure bounded Feign timeouts and do not automatically retry unsafe operations.
- [x] Add focused tests; affected modules passed Maven `verify`.

## Step 15 — Resilience

- [x] Add circuit breakers and meaningful error responses around Order Service calls.
- [x] Stop/restart the project User, Product, and Payment Services individually; verify 503/open-circuit behavior and successful calls after recovery.

## Step 16 — Messaging

- [x] Add durable broker topology, transactional outboxes, and order/payment status events.
- [x] Add database-locked event inboxes and document the event flow.
- [x] Stop/restart the project RabbitMQ container; verify outbox rows remain pending during outage and publish after recovery.
- [x] Republish the same `order.status` event twice; the processed inbox retained one row and the order state did not change.

## Step 17 — Docker

- [x] Add six service Dockerfiles and a Compose stack with MySQL and RabbitMQ.
- [x] Externalize credentials and service URLs; add `.env.example`, `.gitignore`, health checks, and startup dependencies.
- [x] Require database usernames/passwords from environment variables for local service runs.
- [x] Validate Compose configuration; rebuild all six images and restore all eight Compose containers to healthy status.

## Step 18 — Testing

- [x] Add focused tests for checkout pricing/status, ambiguous payments, insufficient stock, payment idempotency, and atomic stock decrement.
- [x] Run full `mvn -B verify` in each of the six independent modules.
- [x] Add/update the Postman collection and environment.
- [x] Exercise the supported user, product, order, and payment CRUD/filter/bulk operations through Gateway; test reservation, checkout, recovery, cancellation, and payment routes.

## Step 19 — Documentation

- [x] Add `docs/` with report, architecture, schema/SQL, APIs, communication diagrams, setup/deployment, tests, screenshot checklist, and viva Q&A.
- [x] Add a root `README.md`.

## Step 20 — Final validation

- [x] Run Maven `verify` in all six independent service modules; 15 tests passed.
- [x] Review source configuration for hardcoded database credentials and add the final submission checklist.
- [x] Verify Discovery Server health and all five registered Eureka client services.
- [x] Smoke-test Gateway user, product, order, and payment routes.
- [x] Run live checkout, payment failure compensation, invalid user/product, insufficient-stock, concurrent reservation, and duplicate-payment checks.
- [x] Validate Postman JSON/default URLs, Mermaid/docs presence, non-destructive SQL init, and all six built image tags.
- [x] Scan project configuration for credentials and update ignore rules for local env files, build output, logs, key material, and workspace-local tasks.
- [!] GitHub publishing is blocked on browser authentication and the absence of local Git metadata; see publishing notes.
- [!] Docker Hub publishing commands are prepared for `bhavanakommineni1708`; login/push are pending visibility confirmation and explicit authorization.

## Validation notes

- All six independent Maven modules passed `mvn -B verify`; the 15 tests run across those modules use H2 or mocks where appropriate.
- The Compose configuration was validated and all six application images rebuilt. All eight project Compose containers are currently healthy.
- Existing host MySQL data and screenshots were not altered. Live scenarios used this project's Compose databases and newly created test records; the named MySQL/RabbitMQ volumes remain.
- The host's existing MySQL port 3306 and gateway port 8080 were occupied, so no unrelated processes were stopped; the project used ports 13306 and 18080.
- Live integration verified successful checkout and inventory decrement, insufficient stock (409), invalid user/product (404), failed payment with inventory restoration, concurrent reservation (one success and one conflict), and duplicate payment replay without a second payment.
- Eureka Discovery Server health was `UP`; API-GATEWAY, ORDER-SERVICE, PAYMENT-SERVICE, PRODUCT-SERVICE, and USER-SERVICE were registered. The registry does not register itself.
- Gateway checks passed for the supported user/product/order/payment CRUD, bulk, filter, reservation, checkout, cancellation, and payment endpoints. The payment API has no update/delete endpoints; the order API has no delete endpoint.
- Circuit breakers opened during isolated User/Product/Payment outages and requests succeeded after the services and Eureka/LoadBalancer discovery recovered. Payment outage validation deliberately left order 19 in `PAYMENT_UNKNOWN` with its reservation held; payment history was empty after recovery, and a subsequent checkout succeeded. Do not release that reservation automatically.
- During the RabbitMQ outage, a successful checkout left its order/payment outbox entries pending. After the broker restarted, both entries were published. Two duplicate deliveries of the same event left one processed inbox row and did not change the order status.
- Postman collection/environment JSON parsed successfully and both default to `http://localhost:18080`. Required documentation, Mermaid diagram, SQL init safety, and all six Docker image tags were verified.
- Security scan found no actual project credential files or recognized key/token patterns. `.env.example` contains local placeholder values; actual `.env` is absent. Local DB credentials and test RabbitMQ credentials use environment variables. `.vscode/tasks.json` is ignored and retained locally.
- Git is installed, but this workspace has no `.git` directory or existing commit history to inspect/preserve. GitHub CLI is installed at `C:\Program Files\GitHub CLI\gh.exe`, but browser authentication as `bhavanakommineni17` is not complete. The unauthenticated GitHub API returned 404 for the target, which cannot distinguish a private repository from a nonexistent one. No remote repository was created, no files were committed, and nothing was pushed.
- Docker Hub username `bhavanakommineni1708` was supplied and the six-image tagging/push command template is prepared. No Docker Hub login or push was attempted; confirm repository visibility and authorize publishing first.
