# Installation and Deployment

## Local applications

1. Install JDK 21, Maven or use each service's `mvnw.cmd`, MySQL, and RabbitMQ.
2. Create schemas from `docs/database.md` or run the safe schema creation statements in `docker/mysql/init.sql`.
3. Set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` per database-backed service. Set `EUREKA_URL` if Eureka is not on localhost.
4. Start Discovery Server, then Product/User/Payment, then Order, then Gateway. Start RabbitMQ before Order and Payment Services.
5. Check Eureka at `http://localhost:8761` and APIs at Gateway port 8080.

## Docker Compose

1. Install Docker Desktop with Compose v2.
2. Copy `.env.example` to `.env` and replace all example passwords with distinct local values. `.env` is ignored by Git.
3. From project root, run `docker compose config` to inspect interpolation, then `docker compose up --build -d`.
4. Check `docker compose ps`, `docker compose logs --tail=100 <service>`, Eureka at `http://localhost:8761`, Rabbit management at `http://localhost:15672`, and the gateway at `http://localhost:${GATEWAY_HOST_PORT}` (18080 with the example file).
5. Stop without deleting data using `docker compose down`. The named MySQL and RabbitMQ volumes persist.

The MySQL init script runs only when the MySQL data directory is first initialized. It only creates schemas. Existing host databases and project screenshots are not modified. To reset containers, inspect volumes and obtain approval before removing any volume because it contains database data.

## Configuration variables

| Variable | Use |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Database connection for each service |
| `EUREKA_URL`, `EUREKA_INSTANCE_HOSTNAME` | Registry address and container identity |
| `FEIGN_CONNECT_TIMEOUT`, `FEIGN_READ_TIMEOUT` | Order Service Feign timeouts in milliseconds |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | Broker connection |
| `MYSQL_ROOT_PASSWORD` | Compose MySQL root password |
| `MYSQL_APP_PASSWORD` | Password for the restricted application database account |
| `RABBITMQ_DEFAULT_USER`, `RABBITMQ_DEFAULT_PASS` | Compose broker credentials |
| `MYSQL_HOST_PORT`, `GATEWAY_HOST_PORT` | Host ports published for MySQL and Gateway |

The default `localhost` values in application properties are local-development fallbacks. Compose explicitly supplies Docker DNS names such as `mysql`, `rabbitmq`, and `discovery-server`.

## Optional Docker Hub publishing

The six Compose-built images can be tagged and pushed to the provided Docker Hub account. The commands below publish both requested tags; run `docker login --username bhavanakommineni1708` first. Do not change repository visibility to public without the owner's confirmation.

```powershell
$namespace = "bhavanakommineni1708"
$tags = @("1.0.0", "latest")
$images = @(
  @{ local = "onlineshopping-discovery-server"; remote = "discovery-server" },
  @{ local = "onlineshopping-api-gateway"; remote = "api-gateway" },
  @{ local = "onlineshopping-product-service"; remote = "product-service" },
  @{ local = "onlineshopping-user-service"; remote = "user-service" },
  @{ local = "onlineshopping-order-service"; remote = "order-service" },
  @{ local = "onlineshopping-payment-service"; remote = "payment-service" }
)

docker login --username $namespace
foreach ($image in $images) {
  foreach ($tag in $tags) {
    docker image tag ($image.local + ":latest") ($namespace + "/" + $image.remote + ":" + $tag)
    if ($LASTEXITCODE -ne 0) { throw "Tag failed: $($image.remote):$tag" }
    docker image push ($namespace + "/" + $image.remote + ":" + $tag)
    if ($LASTEXITCODE -ne 0) { throw "Push failed: $($image.remote):$tag" }
  }
}
```

To run the published images, use the root `docker-compose.hub.yml` override with `docker-compose.yml`, as documented in the README.
