# orders-service

A Spring Boot REST service for placing and cancelling orders. Before it stores an order it reserves
every item with the inventory service over gRPC. It then announces the order on RabbitMQ.

- `POST /orders` with `{"customerId": "...", "items": [{"sku": "...", "quantity": 1, "unitPriceCents": 1299}]}`
  reserves each item, stores the order and publishes `ORDER_PLACED`. Returns 201 with the order.
- `GET /orders/{id}` returns the order.
- `POST /orders/{id}/cancel` releases the reservations and publishes `ORDER_CANCELLED`. Cancelling
  an order that is already cancelled returns 200 and publishes nothing.

Errors are JSON: 400 for an invalid request (field errors listed), 404 for an unknown order,
409 when an item cannot be reserved (any reservations already made for the order are released),
and 503 when the inventory service is down or misses its deadline. A failed order is neither stored
nor published. Orders are kept in memory.

## Place among the three repositories

| Repository | App | Relationship |
|---|---|---|
| [single-repository-tester-has-external-deps](https://github.com/ai-shadowman/single-repository-tester-has-external-deps) (this one) | `orders-service`, Java 11 / Spring Boot 2.3 | the service described here |
| [external-deps-repo-1](https://github.com/ai-shadowman/external-deps-repo-1) | `inventory-grpc`, Java 8 / grpc-java | included as a git submodule at `libs/inventory-grpc` and built as a module of this reactor; `orders-service` compiles against its `InventoryClient` |
| [external-deps-repo-2](https://github.com/ai-shadowman/external-deps-repo-2) | `shipping-notifier`, Python 3.7 | consumes this service's order events from RabbitMQ; shares no code with it |

## Layout

| Path | Contents |
|---|---|
| `pom.xml` | reactor (packaging `pom`): modules `libs/inventory-grpc` and `orders-service` |
| `libs/inventory-grpc` | git submodule of external-deps-repo-1 |
| `orders-service/.../api` | `OrderController`, request and response DTOs, `ApiExceptionHandler` |
| `orders-service/.../domain` | `Order`, `OrderItem`, `OrderStatus` |
| `orders-service/.../service` | `OrderService`, `OrderRepository` and its in-memory implementation, exceptions |
| `orders-service/.../inventory` | `InventoryConfig` (builds the `InventoryClient`), `InventoryGateway`, `InventoryDiagnostics` |
| `orders-service/.../messaging` | `OrderEvent`, `OrderEventPublisher`, `MessagingConfig` |

## Order events

Published to the durable topic exchange `orders.events` with routing key `order.placed` or
`order.cancelled`. Messages are JSON (`application/json`, UTF-8) with persistent delivery:

```json
{
  "eventId": "uuid",
  "eventType": "ORDER_PLACED",
  "orderId": "string",
  "customerId": "string",
  "items": [{"sku": "string", "quantity": 1}],
  "totalCents": 1299,
  "occurredAt": "2026-11-24T15:04:05.000Z"
}
```

`totalCents` is the sum of `quantity * unitPriceCents`. Prices are not sent.

## Configuration

| Environment variable | Default | Purpose |
|---|---|---|
| `RABBITMQ_HOST` | none (required) | broker host |
| `RABBITMQ_PORT` | 5672 | broker port |
| `RABBITMQ_USER` | none (required) | broker user |
| `RABBITMQ_PASSWORD` | none (required) | broker password |
| `INVENTORY_HOST` | localhost | inventory gRPC host |
| `INVENTORY_PORT` | 9090 | inventory gRPC port |
| `INVENTORY_DEADLINE_MILLIS` | 2000 | deadline for each inventory call |
| `INVENTORY_PLAINTEXT` | false | `true` drops TLS on the inventory channel; trusted networks only |
| `INVENTORY_DIAGNOSTIC_SKUS` | empty | comma-separated SKUs whose stock is logged at startup |

The inventory server in external-deps-repo-1 listens in plaintext unless it is given a TLS
certificate, so a local run needs either that certificate or `INVENTORY_PLAINTEXT=true`.

## Build

Clone with the submodule, then build both modules in a container (podman or docker):

```sh
git clone --recursive https://github.com/ai-shadowman/single-repository-tester-has-external-deps.git
cd single-repository-tester-has-external-deps
podman run --rm -v "$PWD":/w -v augur-fixtures-m2:/root/.m2 -w /w \
  maven:3.8-eclipse-temurin-11 mvn -B verify
```

In an existing clone, run `git submodule update --init` first. The runnable jar is
`orders-service/target/orders-service-1.0.0-SNAPSHOT.jar`.

A native build on Apple Silicon macOS fails: the `inventory-grpc` module runs `protoc` 3.12.0 and
`protoc-gen-grpc-java` 1.30.2, which publish no `osx-aarch_64` binaries. The linux-aarch_64 and
linux-x86_64 binaries work, hence the container.

## Pinned versions

All versions are deliberately dated and pinned exactly:

| Component | Version |
|---|---|
| Java | 11 |
| Spring Boot (parent and starters `web`, `amqp`, `validation`, `test`) | 2.3.12.RELEASE |
| commons-lang | 2.6 |
| Joda-Time | 2.9.9 |
| inventory-grpc | 1.0.0-SNAPSHOT (grpc-java 1.30.2, protobuf-java 3.12.0) |

Managed by the Spring Boot 2.3.12 BOM, as resolved: Spring Framework 5.2.15, Spring AMQP 2.2.18,
RabbitMQ amqp-client 5.9.0, Jackson 2.11.4, Tomcat 9.0.46, Hibernate Validator 6.1.7.Final,
Logback 1.2.3, slf4j-api 1.7.30 (the BOM lifts inventory-grpc's 1.7.25), JUnit 4.13.2 run
through the JUnit Vintage engine 5.6.3, Mockito 3.3.3.

No version had to be changed from the starting set to make the build pass. Spring Boot 2.3 no
longer manages Joda-Time, so `orders-service/pom.xml` gives its version explicitly.
