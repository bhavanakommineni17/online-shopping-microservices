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
- [x] Initialize Git on `main`; create the private GitHub repository and push the reviewed project. The remote SHA matched local commit `321a56bc685b58609defee3a0dcfc4deff6528fe`.
- [!] Docker Hub publishing is partial; the requested public visibility was confirmed, but not all tags uploaded. See the exact registry state below.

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
- The project folder initially had no `.git` metadata/history. Git was initialized on `main`; authenticated GitHub identity `bhavanakommineni17` was verified; the target was absent, so a private repository was created. Commit `321a56bc685b58609defee3a0dcfc4deff6528fe` was pushed without force and the remote `main` SHA matched. The staged review covered 215 files; `.env`, Maven `target/`, logs, key material, and `.vscode/tasks.json` were excluded, while `.env.example` and existing screenshots were included.
- Docker Hub repositories were created for all six services. `api-gateway`, `product-service`, `user-service`, `order-service`, and `payment-service` are public. `discovery-server` remains private; the user authorized public visibility, but the Hub API patch did not change it and the browser page still requires sign-in.
- Docker Hub tag results: `discovery-server:1.0.0` and `:latest` were pushed; `api-gateway:1.0.0` and `:latest` were pushed; `product-service:1.0.0` was pushed, but `:latest` failed with `insufficient_scope`; no tags were pushed for User, Order, or Payment. Public Hub API digests verified: API Gateway tags both `sha256:3b825ba5fe1d24ea119704c0bc0a68720b4fd36c38729bbb3069215030309f86`; Product Service `1.0.0` `sha256:b0ef01464f4761e3407c7e345788f13af1ca411aaae67a15ddfa6589e7af109d`. The two private Discovery Server tags were not remotely digest-verified.
- After partial pushes, the Docker credential helper no longer exposed a Docker Hub account in the VS Code task environment; the Docker Hub browser page remained at sign-in. No further pushes were attempted without verified credentials. The six target repositories were not made public except the five created public after explicit confirmation; no existing data or Compose volumes were deleted.
