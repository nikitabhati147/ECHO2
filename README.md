# Echo

**A focused platform for voicing local problems and escalating them until someone acts.**

Someone reports a problem, for example a factory dumping waste near a college. Local residents and students see it in their feed and add their voice. Once enough people have voiced it, Echo sends **one** verified notice to the party directly responsible. If nobody responds in time, the problem escalates automatically: **directly responsible party → local government → NGOs**.

> Status: in active development. Day 1 of 6: domain model and core API.

## Tech stack

| Area | Choice |
|---|---|
| Language / framework | Java 21, Spring Boot 4 |
| Persistence | PostgreSQL, Spring Data JPA (Hibernate), Flyway migrations |
| API | REST, Bean Validation, RFC 9457 problem-detail errors |
| Ops | Spring Actuator health checks, Docker Compose, GitHub Actions CI |
| Testing | JUnit 5, Spring MockMvc full-stack integration tests |

## Running locally

**Option A, no Docker (in-memory H2 in PostgreSQL mode; data resets on restart):**

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,h2
```

**Option B, real PostgreSQL:**

```bash
docker compose up -d
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

The API runs at `http://localhost:8080`. Sample requests are in [`api.http`](api.http).

**Tests:** `./mvnw verify`

## API (v1)

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/problems` | Report a problem. Returns `201` with a `Location` header |
| `GET` | `/api/v1/problems/{id}` | Get one problem |
| `GET` | `/api/v1/problems?category=&status=&locality=&page=&size=` | Feed: newest first, paginated (max 50 per page) |
| `GET` | `/actuator/health` | Health check |

Every error, from any endpoint, has the same JSON shape:

```json
{
  "type": "about:blank",
  "title": "Invalid request",
  "status": 400,
  "detail": "Request validation failed",
  "instance": "/api/v1/problems",
  "errors": { "title": "size must be between 10 and 140" }
}
```

## Design decisions

- **Flyway owns the schema.** Hibernate runs with `ddl-auto=validate`, so it checks the schema but never changes it. Every schema change is a reviewed, versioned SQL file.
- **The database enforces invariants.** `CHECK` constraints on enums and coordinates, and a `UNIQUE (problem_id, user_id)` constraint, make it impossible to voice the same problem twice, even under concurrent requests.
- **DTOs, not entities, at the API boundary.** Entities can change without breaking clients, and internal fields can't leak into responses.
- **No N+1 queries in the feed.** `@EntityGraph` fetches authors in the same query as the page of problems.
- **Stable pagination.** The feed sorts by `(created_at, id)`, so rows with the same timestamp never repeat or go missing between pages.
- **Optimistic locking** (`@Version`) on problems, so concurrent updates fail loudly instead of overwriting each other.
- **Package by feature** (`problem`, `voice`, `authority`, `escalation`, `user`) rather than by layer.
- **"Who is the current user?" sits behind an interface** (`CurrentUserProvider`). It is a demo implementation for now and becomes JWT-based in the next step, with no changes to the code that uses it.

## Roadmap

- [x] Day 1: Domain model, schema, Problem API, validation, error handling, CI
- [ ] Day 2: Authentication (Spring Security + JWT), voicing, user feed
- [ ] Day 3: Escalation engine: state machine, timers, transactional outbox, digest emails
- [ ] Day 4: AI classification and moderation, authority suggestions with human verification
- [ ] Day 5: Test hardening (Testcontainers) and web UI
- [ ] Day 6: Deployment, OpenAPI docs, architecture diagram
