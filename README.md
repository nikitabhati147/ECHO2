# Echo

**Live demo: [echo-dl5f.onrender.com](https://echo-dl5f.onrender.com)** · [API docs](https://echo-dl5f.onrender.com/swagger-ui/index.html)

Click **Log in > Use the demo account**, add your voice to a problem, then open the **Demo inbox** and answer as the authority. It runs on a free plan that sleeps when idle, so the first visit can take a minute or two. No real emails are sent.

**A focused platform for voicing local problems and escalating them until someone acts.**

Someone reports a problem, for example a factory dumping waste near a college. Local residents and students see it in their feed and add their voice. Once enough people have voiced it, Echo sends **one** verified notice to the party directly responsible. If nobody responds in time, the problem escalates automatically: **directly responsible party → local government → NGOs**.

> Status: v1 is live. Next: AI classification and moderation.

## Tech stack

| Area | Choice |
|---|---|
| Language / framework | Java 21, Spring Boot 4 |
| Security | Spring Security, JWT bearer tokens, BCrypt |
| Persistence | PostgreSQL, Spring Data JPA (Hibernate), Flyway migrations |
| API | REST, Bean Validation, RFC 9457 problem-detail errors |
| Email | Transactional outbox; demo inbox by default, SMTP optional |
| Ops | Docker, Render, Spring Actuator health checks, GitHub Actions CI |
| Web page | Plain JavaScript modules served by Spring Boot, no build step |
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

Open `http://localhost:8080` for the web page. Sample requests are in [`api.http`](api.http).

The `dev` profile adds a demo account; its login is in [`R__demo_data.sql`](src/main/resources/db/seed/R__demo_data.sql).

In `dev`, a problem escalates after 3 voices and each level has 2 minutes to reply, so you can watch the whole ladder. The normal settings are 25 voices and 7 days.

Add the `demo` profile (`dev,h2,demo`) for sample problems that are one voice away from escalating.

**No real email is sent by default.** Echo runs in demo mode, where you can read the emails in the Demo inbox and answer them as the authority. Set `MAIL_MODE=smtp` and the `spring.mail.*` settings to send for real.

Outside the `dev` profile you must set `JWT_SECRET` (at least 32 characters). The app refuses to start without it.

**Tests:** `./mvnw verify`

## Deploying

[`render.yaml`](render.yaml) creates the service on Render from the [`Dockerfile`](Dockerfile), using a PostgreSQL database such as Neon. You enter these when Render asks:

| Setting | Value |
|---|---|
| `DB_URL` | `jdbc:postgresql://HOST/DATABASE?sslmode=require` (no user or password in it) |
| `DB_USERNAME`, `DB_PASSWORD` | From the database provider |

Render generates `JWT_SECRET` itself. With Neon, use the direct host, not the one containing `-pooler`: Flyway needs a normal session to lock the database while it migrates.

## How escalation works

```mermaid
stateDiagram-v2
    [*] --> OPEN
    OPEN --> LEVEL_1: enough voices
    LEVEL_1 --> LEVEL_2: no reply in time
    LEVEL_2 --> LEVEL_3: no reply in time
    LEVEL_3 --> CLOSED: no reply in time
    LEVEL_1 --> RESOLVED: authority resolves
    LEVEL_2 --> RESOLVED: authority resolves
    LEVEL_3 --> RESOLVED: authority resolves
    RESOLVED --> LEVEL_2: reporter disputes
    RESOLVED --> LEVEL_3: reporter disputes
    CLOSED --> [*]
```

Level 1 is the directly responsible party, level 2 local government and level 3 NGOs. A level with no matching authority is skipped, and a problem can close early if nobody is left to contact. Acknowledging a problem gives the authority extra time once.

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
| `GET` | `/api/v1/problems/{id}/timeline` | | Every escalation step so far |
| `POST` | `/api/v1/problems/{id}/dispute` | reporter | Reject a false "resolved". Moves it to the next level |
| `GET` | `/api/v1/replies/{token}` | link | What an authority sees after opening its email link |
| `POST` | `/api/v1/replies/{token}` | link | Authority acknowledges or resolves |
| `GET` | `/api/v1/demo/inbox` | | Latest emails. Exists only in demo mode |
| `GET` | `/actuator/health` | | Health check |

Interactive docs are at `/swagger-ui/index.html`.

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

- **Transactional outbox.** The status change, its history entry and its email are saved in one transaction; a background job sends the email with retries. Delivery is *at least once*: an email is never lost, but a crash at the wrong moment can send it twice.
- **Row locks decide races.** Of many simultaneous voices, exactly one triggers the escalation. A missed deadline found by two servers moves the problem one level. Both have concurrency tests.
- **Deadlines live in the database**, so a restart doesn't forget them.
- **Authorities reply through a secret link**, with no account. Only a hash of its token is stored on the problem, and it stops working once the problem moves on. Opening the link changes nothing, because email scanners open links automatically.

- **User text is never treated as HTML.** The page inserts it as plain text, and a Content Security Policy blocks any script that isn't ours.

## Known limitations

- Posts aren't moderated. The public demo deletes everything visitors create after a day.
- The login token is kept in the browser's `localStorage`, which is simple but readable by any script on the page. The Content Security Policy above is what guards it.
- Authorities are matched by place and category only. Two factories in the same area can't be told apart yet, so real sending should wait for a human check.
- There is no screen for managing authorities; they are added in the database.

- No rate limiting on login yet, so password guessing isn't slowed down.
- Email addresses aren't verified, so one person could create several accounts to add extra voices.
- Tokens can't be revoked before they expire, and there are no refresh tokens.

## Roadmap

- [x] Day 1: Domain model, schema, Problem API, validation, error handling, CI
- [x] Day 2: Authentication (Spring Security + JWT), voicing
- [x] Day 3: Escalation engine: state machine, deadlines, transactional outbox
- [ ] Day 4: AI classification and moderation, authority suggestions with human verification
- [x] Day 5: Web page
- [x] Day 6: Docker image, OpenAPI docs, live deployment on Render and Neon
