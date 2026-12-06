# KR Creations POS — Backend

A Point of Sale (POS) system built for **KR Creations**, a graphic design business, to manage customers, design services, orders, payments, and invoicing. This repository is the backend API, built with Spring Boot.

> Pairs with a React + TypeScript frontend — [krc-pos-frontend](https://github.com/KSRanasinghe/krc-pos-frontend).

---

## Tech Stack

- **Language / Framework:** Java 25, Spring Boot 4
- **Database:** PostgreSQL (Spring Data JPA / Hibernate)
- **Authentication:** JWT access tokens + rotating, DB-backed refresh tokens
- **PDF Generation:** Flying Saucer + Thymeleaf (HTML → PDF invoices)
- **API Documentation:** springdoc-openapi / Swagger UI
- **Testing:** JUnit 5 + Mockito
- **CI/CD:** GitHub Actions
- **Containerization:** Docker (multi-stage build)
- **Build Tool:** Maven

---

## Features

- JWT authentication with access/refresh token rotation
- Customer, design task (service), order, payment, and invoice management
- Order line items with price snapshotting, so past invoices stay accurate after price changes
- Payment allocation across invoices with wallet/credit balance handling
- PDF invoice generation per order
- Server-side pagination on list endpoints (orders, invoices, payments, customers)
- Dashboard summary endpoint for key business metrics
- Configurable CORS allow-list and an env-controlled Swagger toggle, so API docs can be disabled in production

---

## Getting Started

### Prerequisites

- Java 25
- Maven (or use the included `./mvnw` wrapper)
- PostgreSQL
- Docker (optional, for containerized runs)

### Environment Variables

Copy `.env.example` to `.env` and fill in real values:

| Variable | Description | Default |
|---|---|---|
| `SPRING_DATASOURCE_URL` | JDBC URL for PostgreSQL | `jdbc:postgresql://localhost:5432/krc_pos_db` |
| `SPRING_DATASOURCE_USERNAME` | Database username | `postgres` |
| `SPRING_DATASOURCE_PASSWORD` | Database password | — (required) |
| `JWT_SECRET` | Secret key used to sign JWT access tokens | — (required) |
| `APP_CORS_ALLOWED_ORIGINS` | Comma-separated list of allowed frontend origins | `http://localhost:5173` |
| `SPRINGDOC_ENABLED` | Enables/disables Swagger UI and the OpenAPI docs endpoint | `true` |

> Never commit real secrets. `.env` is gitignored — only `.env.example` is tracked.

### Running Locally

```bash
git clone https://github.com/KSRanasinghe/krc-pos-backend.git
cd krc-pos-backend
./mvnw spring-boot:run
```

The API starts on `http://localhost:8080`.

### Running Tests

```bash
./mvnw test
```

### Running with Docker

```bash
docker build -t krc-pos-backend .
docker run -p 8080:8080 --env-file .env krc-pos-backend
```

### API Documentation

With `SPRINGDOC_ENABLED=true` (default), Swagger UI is available at:

```
http://localhost:8080/swagger-ui.html
```

### Health Check

```
GET /actuator/health
```

---

## CI/CD

GitHub Actions runs on every push/PR: spins up a disposable Postgres container, runs the test suite, then builds the jar. See [`.github/workflows/ci.yml`](.github/workflows/ci.yml).

---

## Project Structure

```
src/main/java/com/ksr/krc_pos_backend/
├── config/        # Security, CORS, and app configuration
├── controller/     # REST controllers
├── dto/            # Request/response DTOs
├── exception/      # Custom exceptions + global exception handling
├── model/          # JPA entities
├── repo/           # Spring Data JPA repositories
├── security/       # JWT filter, auth provider, refresh token logic
├── service/        # Business logic
└── util/           # Shared utilities
```

---

## Deployment

Deployed as a Docker image on Render, backed by a managed PostgreSQL instance on Neon.

---

## License

Private/internal project for KR Creations. Not currently licensed for public use.
