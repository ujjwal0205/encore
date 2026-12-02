# Encore

[![CI](https://github.com/ujjwal0205/encore/actions/workflows/ci.yml/badge.svg)](https://github.com/ujjwal0205/encore/actions/workflows/ci.yml)

A seat-based ticket booking platform for concerts, comedy, theatre and sports.
The core goal is correctness under load: two people must never book the same seat.

> **Status:** Phase 0 (foundation) is complete. Auth (Phase 1) is next.
> The full plan is in [PRD.md](PRD.md).

## Highlights (planned)

- **No double booking:** seat holds use an atomic conditional `UPDATE`, proven by a test where 100 threads race for one seat.
- **Live seat map:** seats change colour within a second when someone else holds or books them (SSE + Redis pub/sub).
- **Fair waiting room** for high-demand drops, and a **waitlist** that auto-offers released seats.
- **3D stadium:** an open-air football stadium in real metres, with a "view from your seat" camera.
- **Transparent pricing:** the price on the seat is the price you pay.

## Tech stack

| Layer        | Tech                                                           |
| ------------ | -------------------------------------------------------------- |
| Backend      | Java 21, Spring Boot 4, Spring Data JPA, Flyway, PostgreSQL 17 |
| Frontend     | Next.js 16, React 19, TypeScript, Tailwind CSS 4, shadcn/ui    |
| 3D (Phase 6) | Three.js via React Three Fiber                                 |
| Infra        | Docker Compose (Postgres, Redis, Mailpit), GitHub Actions      |
| Testing      | JUnit 5, MockMvc, Testcontainers                               |

## Architecture

```mermaid
flowchart LR
    Browser -->|:3001| Next[Next.js frontend]
    Next -->|/api/* proxy| API[Spring Boot API :8081]
    API --> PG[(PostgreSQL)]
    API -.->|Phase 2+| Redis[(Redis)]
```

The backend is a modular monolith: one deployable app, split into feature packages
with clear boundaries.

## Run locally

**Requirements:** Java 21, Node 24+, Docker.

```bash
# 1. Configuration: copy the example and set a password
cp .env.example .env

# 2. Start Postgres, Redis and Mailpit
docker compose up -d

# 3. Backend (http://localhost:8081)
cd backend
./mvnw spring-boot:run

# 4. Frontend (http://localhost:3001), in a second terminal from the repo root
cd frontend
npm install
npm run dev
```

Open http://localhost:3001. The home page shows whether the backend is up.

## Tests

```bash
(cd backend && ./mvnw verify)           # needs Docker (Testcontainers)
(cd frontend && npm run lint && npm run build)
```

CI runs both on every push and pull request.

## Roadmap

| Phase | Scope                                                                   | Status  |
| ----- | ----------------------------------------------------------------------- | ------- |
| 0     | Foundation: config, Flyway, health check, error handling, app shell, CI | ✅ Done |
| 1     | Auth: JWT access token, rotating refresh token, roles                   | ⏳ Next |
| 2     | Venues, events and shows                                                |         |
| 3     | Seat map, atomic holds, Best Seats finder                               |         |
| 4     | Checkout, tickets with QR, email                                        |         |
| 5     | Live seat map, waiting room, waitlist                                   |         |
| 6     | 3D stadium                                                              |         |
