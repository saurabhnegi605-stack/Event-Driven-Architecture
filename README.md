# Event-Driven Order Processing System

Microservices project using Spring Boot, Kafka, MySQL and Docker.

## Run infrastructure

```bash
cp .env.example .env
docker compose up -d
```

| Service  | URL / Port |
|----------|-----------|
| Kafka    | localhost:9092 |
| MySQL    | localhost:3307 |
| MailHog  | http://localhost:8025 |