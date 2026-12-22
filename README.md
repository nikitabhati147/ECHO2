# Echo

**A focused platform for voicing local problems and escalating them until someone acts.**

Someone reports a problem, for example a factory dumping waste near a college. Local residents and students see it in their feed and add their voice. Once enough people have voiced it, Echo sends **one** verified notice to the party directly responsible. If nobody responds in time, the problem escalates automatically: **directly responsible party → local government → NGOs**.

> Status: in active development. Day 2 of 6: accounts and voicing.

## Tech stack

| Area | Choice |
|---|---|
| Language / framework | Java 21, Spring Boot 4 |
| Security | Spring Security, JWT bearer tokens, BCrypt |
| Persistence | PostgreSQL, Spring Data JPA (Hibernate), Flyway migrations |
| API | REST, Bean Validation, RFC 9457 problem-detail errors |
| Ops | Spring Actuator health checks, Docker Compose, GitHub Actions CI |
| Testing | JUnit 5, Spring MockMvc full-stack integration tests; H2 locally, real PostgreSQL in CI |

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

The `dev` profile adds a demo account; its login is in [`R__demo_data.sql`](src/main/resources/db/seed/R__demo_data.sql).

Outside the `dev` profile you must set `JWT_SECRET` (at least 32 characters). The app refuses to start without it.

**Tests:** `./mvnw verify`

## API (v1)

| Method | Path | Login? | Description |
|---|---|---|---|
| `POST` | `/api/v1/auth/register` | | Create an account. Returns an access token |
| `POST` | `/api/v1/auth/login` | | Exchange email and password for an access token |
| `GET` | `/api/v1/auth/me` | yes | The logged-in user |
| `POST` | `/api/v1/problems` | yes | Report a problem. Returns `201` with a `Location` header |
| `PUT` | `/api/v1/problems/{id}/voice` | yes | Add your voice. Safe to repeat |
| `DELETE` | `/api/v1/problems/{id}/voice` | yes | Remove your voice. Safe to repeat |
| `GET` | `/api/v1/problems/{id}` | | Get one problem |
| `GET` | `/api/v1/problems?category=&status=&locality=&page=&size=` | | Feed: newest first, paginated (max 50 per page) |
| `GET` | `/actuator/health` | | Health check |

Send the token as `Authorization: Bearer <accessToken>`. Tokens last one hour.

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
- **"Who is the current user?" sits behind an interface** (`CurrentUserProvider`). Swapping the first demo implementation for the JWT one needed no change to `ProblemService`.
- **Protected by default.** Only reading, registering and logging in are public. Any new endpoint needs a token unless it is explicitly opened.
- **Voicing is idempotent** (`PUT`/`DELETE`, `INSERT ... ON CONFLICT DO NOTHING`). Double clicks and retries count once, and the counter is changed by the database (`voice_count + 1`), so simultaneous voices aren't lost. Both cases have concurrency tests.
- **Login doesn't reveal who has an account.** A wrong password and an unknown email give the same response and do the same hashing work.

## Known limitations

- No rate limiting on login yet, so password guessing isn't slowed down.
- Email addresses aren't verified, so one person could create several accounts to add extra voices.
- Tokens can't be revoked before they expire, and there are no refresh tokens.

## Roadmap

- [x] Day 1: Domain model, schema, Problem API, validation, error handling, CI
- [x] Day 2: Authentication (Spring Security + JWT), voicing
- [ ] Day 3: Escalation engine: state machine, timers, transactional outbox, digest emails
- [ ] Day 4: AI classification and moderation, authority suggestions with human verification
- [ ] Day 5: Test hardening (Testcontainers) and web UI
- [ ] Day 6: Deployment, OpenAPI docs, architecture diagram
