# Event-Driven Order Processing System

![CI](https://github.com/saurabhnegi605-stack/Event-Driven-Architechture/actions/workflows/ci.yml/badge.svg)

Three Spring Boot microservices that process an order through Apache Kafka events, using a
choreography-based saga. Each service owns its own MySQL database. There are no direct
service-to-service calls.

## Architecture

```mermaid
flowchart LR
    Client([Client]) -->|"POST /api/orders"| OS[order-service]
    OS -->|"OrderCreated (outbox)"| T1[["order-events"]]
    T1 --> IS[inventory-service]
    IS -->|"RESERVED / FAILED (outbox)"| T2[["inventory-events"]]
    T2 -->|"confirm or reject order"| OS
    T2 --> NS[notification-service]
    NS -->|SMTP| MH[(MailHog)]
    OS --- DB1[(order_db)]
    IS --- DB2[(inventory_db)]
    NS --- DB3[(notification_db)]
```

## Order flow

1. `POST /api/orders` saves the order as `PENDING` and writes an `OrderCreated` row to the outbox, in one transaction.
2. The outbox relay publishes the event to Kafka (key = `orderId`).
3. inventory-service reserves stock for all items atomically (all or nothing) and publishes `RESERVED` or `FAILED`.
4. order-service moves the order to `CONFIRMED` or `REJECTED`.
5. notification-service sends a confirmation or rejection email.

## Reliability features

| Feature | How |
|---|---|
| No lost events | Transactional outbox with a polling relay (at-least-once publishing) |
| No duplicate effects | Idempotent consumers: unique `eventId` in a `processed_events` table (inventory), unique `event_id` (notification), state guard (order) |
| Overselling protection | Atomic conditional `UPDATE ... WHERE available_quantity >= ?` plus a `CHECK` constraint |
| Failure handling | Exponential backoff retries (1s, 2s, 4s), then a dead letter topic per service |
| Poison pills | `ErrorHandlingDeserializer` sends unreadable messages straight to the DLT |

## Tech stack

Java 21, Spring Boot, Spring Kafka, Spring Data JPA, MySQL 8, Flyway, Apache Kafka (KRaft),
MailHog, Docker and Docker Compose, JUnit 5, Mockito, Testcontainers, Awaitility,
GitHub Actions, Spring Boot Actuator.

## Run everything

```bash
cp .env.example .env
docker compose up -d --build
```

| Component | URL |
|---|---|
| order-service API | http://localhost:8081/api/orders |
| Health checks | http://localhost:8081/actuator/health (also 8082, 8083) |
| MailHog inbox | http://localhost:8025 |
| MySQL (from host) | localhost:3307 |
| Kafka (from host) | localhost:9092 |

Try it:

```bash
curl -X POST http://localhost:8081/api/orders -H "Content-Type: application/json" \
  -d '{"customerEmail":"you@example.com","items":[{"sku":"MOUSE-001","quantity":1,"unitPrice":25.50}]}'
```

Seeded SKUs: `LAPTOP-001` (10), `MOUSE-001` (100), `KEYBOARD-001` (5).

## Run the tests

Docker must be running. The integration tests start their own MySQL and Kafka containers.

```bash
cd order-service && mvn verify
```

## Design decisions and known limitations

- **One MySQL container, three databases and users.** Logically separate per service, physically shared to keep local setup simple.
- **Events are the contract.** Each service has its own event classes. There is no shared library.
- **Polling outbox, not CDC.** Simple, but adds up to about 1 second of latency. Debezium would be the next step.
- **Dead letter topics are not replayed automatically.** Re-driving them is a manual step.
- **No authentication** on the API or on Actuator. This is a backend-patterns project, not a security one.
- **At-least-once delivery.** Email cannot be truly exactly-once, but duplicates are very unlikely.
