# SensorWatch

**A real-time IoT monitoring backend built with Java, Spring Boot and PostgreSQL.**

Simulated sensors send temperature and battery readings to a secured REST API. The server stores every reading, checks it against alert rules you define, and pushes live readings and alarms to connected clients over WebSocket.

![Java](https://img.shields.io/badge/Java-25-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-336791)
![License](https://img.shields.io/badge/License-MIT-blue)

> **Project status:** the backend is complete and tested. A React dashboard, Docker Compose and CI are planned, see the [roadmap](#roadmap).

## Table of contents

- [Why I built this](#why-i-built-this)
- [Features](#features)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
- [Getting started](#getting-started)
- [API reference](#api-reference)
- [Live updates over WebSocket](#live-updates-over-websocket)
- [Configuration](#configuration)
- [Running the tests](#running-the-tests)
- [Project structure](#project-structure)
- [Data model](#data-model)
- [Security notes](#security-notes)
- [Documentation](#documentation)
- [Roadmap](#roadmap)
- [Author](#author)
- [License](#license)

## Why I built this

I wanted to build the complete backend chain myself, from the data model to live messaging: a layered Spring Boot application, JWT authentication with roles, scheduled data generation, an alert engine, and real-time updates. It is inspired by the real-time IoT dashboard I worked on during my APL placement. The device data is simulated, so the project runs on any computer without hardware.

## Features

- **Device management:** create, read, update and delete devices through a REST API
- **Sensor readings:** store readings per device and fetch the latest 100
- **Alert rules:** define limits per device (for example, temperature above 40 °C)
- **Alert engine:** every new reading is checked against the rules, with a 60-second cooldown so the same rule does not fire on every reading
- **Data simulator:** a scheduled job generates realistic temperature and battery readings every 5 seconds
- **Live updates:** new readings and alerts are pushed to subscribers over WebSocket (STOMP)
- **Authentication and roles:** JWT login with `ADMIN` (full access) and `VIEWER` (read-only) roles
- **Validation and error handling:** clean JSON error responses with correct status codes
- **Unit tests:** JUnit 5 and Mockito tests for the services and the alert engine

## Tech stack

| Layer | Technology |
| --- | --- |
| Language | Java 25 |
| Framework | Spring Boot 4.2 (Spring Web, Spring Data JPA, Spring Security, Spring WebSocket) |
| Database | PostgreSQL 16 (Hibernate as the JPA provider) |
| Security | JWT (jjwt 0.12), BCrypt password hashing |
| Messaging | STOMP over WebSocket, in-memory simple broker |
| Build | Maven (wrapper included) |
| Testing | JUnit 5, Mockito, Spring Boot Test |
| Tooling | Lombok, Docker (for the database) |

## Architecture

```mermaid
flowchart LR
    SIM["Sensor simulator<br/>(scheduled job)"] --> RS["ReadingService"]
    CLIENT["Postman / dashboard"] -- "REST + JWT" --> API["REST controllers"]
    API --> RS
    RS --> DB[("PostgreSQL")]
    RS --> AE["AlertEngine"]
    AE --> DB
    RS -- "/topic/readings" --> WS["WebSocket (STOMP)"]
    AE -- "/topic/alerts" --> WS
    WS --> CLIENT
```

**How a reading travels through the system**

1. The simulator (or a `POST` request) hands the reading to `ReadingService.record(...)`.
2. The reading is saved to PostgreSQL.
3. The `AlertEngine` compares it with the device's alert rules and saves an `Alert` if a limit is crossed.
4. The reading and any new alert are published to `/topic/readings` and `/topic/alerts`.
5. Every connected client receives them instantly.

The code follows a simple layered design: `controller → service → repository → database`. Controllers only handle HTTP, services hold the logic, and repositories talk to the database.

## Getting started

### Prerequisites

- JDK 25
- Docker Desktop (for PostgreSQL)
- Git
- Optional: Postman (to try the API) and Node.js 20+ (for the WebSocket test client)

### 1. Clone the repository

```bash
git clone https://github.com/Gloriane7767/boat-iot-backend.git
cd boat-iot-backend
```

### 2. Start PostgreSQL in Docker

Run this once, as a single line:

```bash
docker run --name sensorwatch-db -e POSTGRES_DB=sensorwatch -e POSTGRES_USER=sensorwatch -e POSTGRES_PASSWORD=sensorwatch -p 5432:5432 -v sensorwatch-data:/var/lib/postgresql/data -d postgres:16
```

Next time, start it with `docker start sensorwatch-db`.

### 3. Run the application

```bash
# Windows (PowerShell)
.\mvnw spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

Wait for `Started BoatIotBackendApplication`. The API is now available at **http://localhost:8081**.

### 4. Try it

1. **Log in** with `POST /api/auth/login` and copy the `token` from the response.
2. **Create a device** with `POST /api/devices`, sending the token as `Authorization: Bearer <token>`.
3. **Wait ten seconds**, then call `GET /api/devices/1/readings` to see the simulated data.
4. **Create an alert rule** with `POST /api/devices/1/rules`.
5. **Check `GET /api/alerts`**, or connect over [WebSocket](#live-updates-over-websocket) to watch alerts arrive live.

```bash
# 1. log in
curl -s -X POST http://localhost:8081/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'

# 2. create a device (replace TOKEN)
curl -s -X POST http://localhost:8081/api/devices \
  -H "Authorization: Bearer TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Engine sensor","type":"temperature"}'
```

On Windows, Postman is the easiest way to send these requests.

### Demo accounts

These accounts are created automatically at startup, **for local development only**.

| Role | Username | Password | Permissions |
| --- | --- | --- | --- |
| Admin | `admin` | `admin123` | read and change everything |
| Viewer | `viewer` | `viewer123` | read only |

## API reference

All endpoints except login require the header `Authorization: Bearer <token>`.

| Method | Endpoint | Description | Role |
| --- | --- | --- | --- |
| POST | `/api/auth/login` | Log in and receive a JWT | public |
| GET | `/api/devices` | List devices | VIEWER, ADMIN |
| GET | `/api/devices/{id}` | Get one device | VIEWER, ADMIN |
| POST | `/api/devices` | Create a device | ADMIN |
| PUT | `/api/devices/{id}` | Update a device | ADMIN |
| DELETE | `/api/devices/{id}` | Delete a device and its readings, rules and alerts | ADMIN |
| GET | `/api/devices/{id}/readings` | Latest 100 readings, newest first | VIEWER, ADMIN |
| POST | `/api/devices/{id}/readings` | Add a reading manually | ADMIN |
| GET | `/api/devices/{id}/rules` | List a device's alert rules | VIEWER, ADMIN |
| POST | `/api/devices/{id}/rules` | Create an alert rule | ADMIN |
| DELETE | `/api/rules/{ruleId}` | Delete a rule and its alerts | ADMIN |
| GET | `/api/alerts` | Latest 50 alerts | VIEWER, ADMIN |

**Example request bodies**

```json
// POST /api/devices
{ "name": "Engine sensor", "type": "temperature" }

// POST /api/devices/1/readings
{ "metric": "temperature", "value": 23.5 }

// POST /api/devices/1/rules   (operator: GREATER_THAN or LESS_THAN)
{ "metric": "temperature", "operator": "GREATER_THAN", "threshold": 40 }
```

**Status codes:** `200` OK, `201` created, `204` deleted, `400` validation error, `401` missing or invalid token, `403` role not allowed, `404` not found.

## Live updates over WebSocket

Connect to `ws://localhost:8081/ws` using STOMP. The JWT is checked in the STOMP `CONNECT` frame, so connections without a valid token are rejected.

```javascript
import { Client } from '@stomp/stompjs';

const client = new Client({
  brokerURL: 'ws://localhost:8081/ws',
  connectHeaders: { Authorization: `Bearer ${token}` },
  onConnect: () => {
    client.subscribe('/topic/readings', m => console.log('reading', JSON.parse(m.body)));
    client.subscribe('/topic/alerts',   m => console.log('alert',   JSON.parse(m.body)));
  },
});
client.activate();
```

| Topic | Payload |
| --- | --- |
| `/topic/readings` | `{ deviceId, deviceName, metric, value, recordedAt }` |
| `/topic/alerts` | `{ id, deviceId, deviceName, metric, operator, threshold, value, triggeredAt }` |

## Configuration

Settings live in `src/main/resources/application.yml`. Environment variables override them.

| Setting | Description | Default |
| --- | --- | --- |
| `server.port` | HTTP port | `8081` |
| `spring.datasource.url` | JDBC URL of the database | `jdbc:postgresql://localhost:5432/sensorwatch` |
| `spring.datasource.username` / `password` | Database credentials | `sensorwatch` / `sensorwatch` |
| `JWT_SECRET` | Secret used to sign tokens, at least 32 characters. **Change it for any real deployment** | demo value |
| `app.jwt.expiration-ms` | Token lifetime | `3600000` (1 hour) |
| `SIMULATOR_ENABLED` | Turn the data simulator on or off | `true` |
| `app.simulator.interval-ms` | Time between simulator runs | `5000` |
| `app.alerts.cooldown-seconds` | Minimum time between alerts from the same rule | `60` |
| `app.cors.allowed-origins` | Browser origin allowed to call the API | `http://localhost:5173` |

## Running the tests

```bash
./mvnw test        # Windows: .\mvnw test
```

- **Unit tests** cover `JwtService`, `AuthService`, `DeviceService`, `ReadingService` and the `AlertEngine`. They use Mockito and need no database.
- **`BoatIotBackendApplicationTests`** starts the whole application, so Docker and the PostgreSQL container must be running.

## Project structure

```
src/main/java/com/gloriane/boatiotbackend/
├── config/        security rules, JWT filter, WebSocket setup, demo-user seeding
├── controller/    REST endpoints (HTTP only, no logic)
├── dto/           request and response shapes of the API
├── entity/        database tables (JPA entities and enums)
├── exception/     error handling and clean error responses
├── repository/    database access (Spring Data JPA)
├── service/       business logic, JWT, alert engine, live-update publisher
└── simulator/     scheduled sensor data generator
```

## Data model

```mermaid
erDiagram
    DEVICE ||--o{ READING : produces
    DEVICE ||--o{ ALERT_RULE : has
    ALERT_RULE ||--o{ ALERT : triggers
    DEVICE {
        long id
        string name
        string type
        string status
    }
    READING {
        long id
        string metric
        double value
        instant recordedAt
    }
    ALERT_RULE {
        long id
        string metric
        string operator
        double threshold
    }
    ALERT {
        long id
        double value
        instant triggeredAt
    }
    USERS {
        long id
        string username
        string password
        string role
    }
```

## Security notes

- Passwords are stored as **BCrypt hashes**, never as plain text.
- Authentication is **stateless**: the server keeps no sessions, and every request proves itself with a signed JWT.
- CSRF protection is disabled because the API uses tokens in a header rather than cookies.
- The demo accounts and the default `JWT_SECRET` are for local development. Before any deployment, set a strong `JWT_SECRET` through an environment variable and remove or change the seeded accounts.

## Documentation

A complete step-by-step guide to how this backend was built, class by class, with the code explained line by line, is in [`docs/DEVELOPMENT_GUIDE.md`](docs/DEVELOPMENT_GUIDE.md).

## Roadmap

- [x] Data model and repositories
- [x] REST API with validation and error handling
- [x] JWT authentication with roles
- [x] Sensor simulator and alert engine
- [x] Live updates over WebSocket
- [ ] React dashboard (login, device list, live charts, alert panel)
- [ ] Dockerfile and Docker Compose
- [ ] GitHub Actions CI
- [ ] Integration tests with Testcontainers
- [ ] OpenAPI / Swagger documentation
- [ ] Pagination, refresh tokens, cleanup of old readings

## Author

**Glory Ngum Foncha**, junior fullstack developer, Sweden
GitHub: [@Gloriane7767](https://github.com/Gloriane7767)
<!-- Add your LinkedIn link here -->

## License

This project is licensed under the MIT License. See the `LICENSE` file for details.
