# Online Shopping Microservices

A Java 21 / Spring Boot 3.5.16 e-commerce backend composed of six independently deployable applications. The services use Spring Data JPA and MySQL, Eureka for service discovery, Spring Cloud Gateway for a single API entry point, OpenFeign for synchronous order checkout calls, and RabbitMQ for durable status events.

## Services and ports

| Application | Port | Purpose |
|---|---:|---|
| Discovery Server | 8761 | Eureka service registry |
| API Gateway | 8080 in container | Routes public `/api/**` requests |
| Product Service | 8081 | Catalog and atomic inventory reservations |
| User Service | 8082 | User CRUD and password hashing |
| Order Service | 8083 | Order CRUD and orchestrated checkout |
| Payment Service | 8084 | Simulated, idempotent payment processing |
| MySQL | 3306 | Separate schemas per data-owning service |
| RabbitMQ | 5672 / 15672 | Status-event broker / local management UI |

## What is implemented

- Checkout validates user and product through Feign; unit price is taken from Product Service, never from the checkout request.
- Product stock is reserved atomically with a conditional database update and a reservation record. Repeating the same reservation ID is safe; release is idempotent.
- Orders are persisted before remote inventory/payment work. Uncertain outcomes are represented explicitly (`STOCK_RESERVATION_UNKNOWN`, `PAYMENT_UNKNOWN`, `COMPENSATION_PENDING`) rather than blindly repeating a payment or releasing reserved stock.
- Payment Service serializes processing per order using a database lock row. A repeated request with the same order, amount, and method returns the existing result.
- Feign requests have bounded connect/read timeouts. Order Service uses circuit breakers and does not configure automatic retries.
- Order and payment status events use transactional outboxes and durable RabbitMQ queues. Consumers record event IDs under database locks to avoid applying duplicates.
- Database and service URLs are configurable with environment variables; Docker Compose uses container DNS names.

The original direct order-creation endpoint remains for compatibility with the earlier CRUD exercise. Use `POST /api/orders/checkout` for the validated, stock-reserving, payment-aware flow. The compatibility endpoint is not a substitute for checkout.

## Local setup

Prerequisites: JDK 21, Maven (or the included wrapper in each service), MySQL, and RabbitMQ. Create the four schemas `userdb`, `productdb`, `orderdb`, and `paymentdb`, then start Discovery Server before the clients. Set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` for each database-backed service and set `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` for Order and Payment Services. Do not put credentials in source files.

Start each application in a separate terminal from its own service directory:

```powershell
.\mvnw.cmd spring-boot:run
```

Suggested startup order: Discovery Server, MySQL and RabbitMQ, Product Service, User Service, Payment Service, Order Service, then API Gateway. The individual ports remain usable for local development; normal client traffic can use `http://localhost:8080`.

## Docker Compose

1. Copy `.env.example` to `.env`.
2. Replace all example passwords with strong, distinct local-only values.
3. Run `docker compose up --build -d` from the project root.
4. Check `docker compose ps` and `http://localhost:8761` for the five registered Eureka clients (the registry does not register itself).
5. Send application traffic through `http://localhost:${GATEWAY_HOST_PORT}` (the example config uses port 18080).
6. Stop the stack with `docker compose down` (this retains named database/broker volumes).

Compose creates the four schemas on first MySQL volume initialization and gives the services a dedicated `shopping_app` account rather than the MySQL root account. The example uses host port 13306 for MySQL and 18080 for the gateway to avoid common local conflicts; change `MYSQL_HOST_PORT` and `GATEWAY_HOST_PORT` in `.env` if needed. It does not erase existing host MySQL data. Do not use `docker compose down -v` unless you explicitly intend to delete the Compose volumes.

## GitHub and published Docker images

Source repository: [github.com/bhavanakommineni17/online-shopping-microservices](https://github.com/bhavanakommineni17/online-shopping-microservices). The repository is private; authenticate with an account that has access before cloning.

The six Docker Hub repositories are:

- [discovery-server](https://hub.docker.com/r/bhavanakommineni1708/discovery-server)
- [api-gateway](https://hub.docker.com/r/bhavanakommineni1708/api-gateway)
- [product-service](https://hub.docker.com/r/bhavanakommineni1708/product-service)
- [user-service](https://hub.docker.com/r/bhavanakommineni1708/user-service)
- [order-service](https://hub.docker.com/r/bhavanakommineni1708/order-service)
- [payment-service](https://hub.docker.com/r/bhavanakommineni1708/payment-service)

The requested tags are `1.0.0` and `latest`. Tag availability and current repository visibility are recorded in [TASKS.md](TASKS.md); confirm the required tags exist before pulling. Docker Hub access depends on each repository's visibility and the pulling account's permissions.

### Clone, build, and run from source

```powershell
git clone https://github.com/bhavanakommineni17/online-shopping-microservices.git
Set-Location online-shopping-microservices
Copy-Item .env.example .env
# Edit .env and set distinct local passwords before starting.
docker compose up --build -d
docker compose ps
```

### Pull and run the published images

Create and edit `.env` as above, then authenticate to Docker Hub if prompted. The registry Compose override uses the pinned `1.0.0` tag by default; set `IMAGE_TAG=latest` in `.env` to select the moving tag. These commands require the selected tag to have been published for every service.

```powershell
docker login --username bhavanakommineni1708
docker compose --env-file .env -f docker-compose.yml -f docker-compose.hub.yml pull
docker compose --env-file .env -f docker-compose.yml -f docker-compose.hub.yml up -d --no-build
docker compose ps
```

Use the same two `-f` options for subsequent `docker compose` commands on that deployment. Stop it without deleting persisted databases using `docker compose -f docker-compose.yml -f docker-compose.hub.yml down` (do not add `-v` unless you intend to delete the volumes).

## Checkout request

```http
POST http://localhost:18080/api/orders/checkout
Content-Type: application/json

{
  "userId": 1,
  "productId": 1,
  "quantity": 2,
  "paymentMethod": "UPI"
}
```

The response contains the authoritative unit price and calculated total. A total over the simulator's configured threshold produces a failed payment and triggers idempotent stock release. If a timeout makes a payment outcome ambiguous, the response includes the order ID; inspect the order and call `POST /api/orders/{id}/reconcile-payment`. The endpoint only queries payment history—it never repeats a payment. For orders left in `STOCK_RESERVATION_PENDING` or `STOCK_RESERVATION_UNKNOWN`, `POST /api/orders/{id}/retry-stock-reservation` repeats only the idempotent reservation operation before starting the payment flow. Stock release compensation can be retried at `POST /api/orders/{id}/retry-stock-compensation`.

## Tests and verification

Each Maven application has its own `pom.xml`; run tests from the relevant module:

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

The test classpath uses isolated H2 databases where persistence is needed; no production MySQL records are used by unit tests. Additional checks and live-service scenarios are in [docs/testing.md](docs/testing.md). Validation results and remaining unverified scenarios are tracked in [TASKS.md](TASKS.md).

## Project demonstration

1. Start the Compose deployment as described above and wait until `docker compose ps` reports healthy services.
2. Show Discovery Server health at `http://localhost:8761/actuator/health` and the five registered Eureka clients at `http://localhost:8761`.
3. Import the Postman collection and environment, whose default Compose Gateway URL is `http://localhost:18080`.
4. Create a test user and product, then call `POST /api/orders/checkout`. Explain that Order Service looks up the catalog price, reserves stock, requests payment, and records status events in its transactional outbox.
5. Demonstrate an insufficient-stock response and a simulated payment failure with a disposable test product; verify the inventory result through Product Service.
6. Show the order/payment status routes and RabbitMQ queues. Use the architecture diagram and viva questions to explain discovery, Feign calls, circuit breakers, outbox publishing, and duplicate-event handling.

## Documentation and submission

- [Project report](docs/project-report.md)
- [Architecture](docs/architecture.md)
- [Database schema and SQL](docs/database.md)
- [API guide](docs/api.md)
- [Inter-service/event flow](docs/communication.md)
- [Install and Docker guide](docs/deployment.md)
- [Testing and screenshot checklist](docs/testing.md)
- [Viva questions](docs/viva.md)
- [Final checklist](docs/submission-checklist.md)
- [Postman collection](postman/Online-Shopping.postman_collection.json) and [environment](postman/Online-Shopping.postman_environment.json)

Existing screenshots in each service's `ScreenShots` directory are retained; add only genuine screenshots from your own test runs.
