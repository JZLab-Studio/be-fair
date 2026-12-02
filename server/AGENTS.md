# AGENTS.md — server module

Scoped guidance for the `server` module.
Read the root [`AGENTS.md`](../AGENTS.md) first for project-wide rules.

## Purpose

`server` is the **Ktor/Netty JVM backend**. It depends on `core` for shared logic and models.
Server-only code lives here; anything shared with mobile goes in `core`.

## Package Layout

```
server/src/
  main/kotlin/dev/jakubzika/befair/
    Application.kt    ← entry point (main) + Application.module(config)
    AppConfig.kt      ← Env, AppConfig, ConfigReader (APP_ENV handling)
  test/kotlin/dev/jakubzika/befair/
    ApplicationTest.kt
```

## Entry Point & Routing

`Application.kt` contains two things:
- `fun main()` — starts the embedded Netty server on `SERVER_PORT` (from `core/Constants.kt`).
- `fun Application.module()` — installs plugins and registers routes.

Keep `module()` readable: extract large route groups into dedicated extension functions.

```kotlin
// Application.kt
fun Application.module() {
    configureRouting()
    // configureSerialization()
    // configureAuth()
}

// Routing.kt (new file, if needed)
fun Application.configureRouting() {
    routing {
        get("/") { … }
        route("/api/v1") {
            profileRoutes()
        }
    }
}
```

## Adding a Route

1. Add the route inside the appropriate `routing { }` block, or in a new `fun Application.configure<Feature>()` extension.
2. Define `@Serializable` response/request data classes in the same file or a dedicated `model/` package.
3. Install `ContentNegotiation` with `json()` if returning JSON (add `ktor-server-content-negotiation` to `gradle/libs.versions.toml` when first needed).
4. Write a `testApplication` test (see Testing section below).

## Environments (DEV / PROD)

One artifact, two modes, chosen at runtime by `APP_ENV` (`AppConfig.kt`). Anything other than
`development` (case-insensitive), including unset, is **PROD**; DEV is always opt-in.

| Variable | DEV | PROD |
|---|---|---|
| `APP_ENV` | `development` (opt-in) | unset or anything else = production |
| `JWT_SECRET` | labelled dev-only value | **required**, at least 32 characters |
| `DATABASE_URL` | `jdbc:postgresql://localhost:5432/befair` | **required** |
| `DATABASE_USER` | `befair` | **required** |
| `DATABASE_PASSWORD` | `befair` | **required** |
| `DATABASE_MAX_POOL_SIZE` | `10` | `10` (optional) |
| `LOG_LEVEL` | `DEBUG` via `:server:run` / compose | `INFO` unless overridden |

Anything but `APP_ENV=development` is production, so a forgotten variable can never enable dev
behaviour. In PROD the server exits non-zero at startup, naming every missing variable. DEV
prints OTP codes to the console and enables Ktor development mode; PROD never prints OTPs and
currently has no email provider, so it fails fast with "No email provider configured" until one
is added. The JWT secret that was committed to git history is compromised: generate a fresh
one for any deployment (e.g. `openssl rand -base64 48`) and never reuse the dev value. In a real
deployment, inject these variables from the platform's secret store; keep `.env` git-ignored.

Rules:
- Read configuration only through `AppConfig` / `ConfigReader.required(name, devDefault)`; never
  add a literal secret or a PROD fallback.
- Behaviour differences go through interfaces chosen once at startup (`EmailService.forEnv`),
  not scattered `if (isDev)` checks.
- `JwtConfig` is built from `AppConfig.jwtSecret` in `module(config)`.
- Tests build `AppConfig` explicitly (`TestConfig`) and never depend on `APP_ENV`.
- Gradle `run` sets `APP_ENV=development` and `LOG_LEVEL=DEBUG`; the Dockerfile sets neither.
- Follow-up: a PROD `EmailService` (SMTP / transactional API) and a CI job that boots the image
  with no env and asserts failure (needs `.github/` approval).

## Database (Exposed + PostgreSQL)

The server runs on PostgreSQL through a HikariCP pool. `exposed-core`, `exposed-jdbc`,
`postgresql`, and `hikari` are wired in `server/build.gradle.kts`.

`DatabaseFactory.init()` builds the pool and is **idempotent** — the first call connects and
later calls return the same `Database`. Never bypass it with your own `Database.connect`, or
the process ends up with one pool per caller.

Connection settings come from the environment via `DatabaseConfig.fromEnv()` (see
"Environments" below). In PROD, `DATABASE_URL`, `DATABASE_USER` and `DATABASE_PASSWORD` are
required; in DEV they default to a local database so `./gradlew :server:run` works with no
setup. `DATABASE_MAX_POOL_SIZE` is optional (default `10`).

Conventions when using Exposed:
- Define table objects as `object MyTable : Table("my_table") { … }` in a `db/` package.
- Wrap all DB access in `transaction { … }` blocks.
- Keep table definitions dialect-neutral; let Exposed generate the SQL (`upsert` becomes
  `ON CONFLICT` on Postgres) rather than writing raw statements.

⚠️ **Never recover from a failed statement inside the same transaction.** PostgreSQL aborts
the whole transaction when a statement fails and refuses every later command with `25P02`, so
"insert, catch the constraint violation, then query the existing row" does not work — the
recovery query fails too. Let the database resolve the conflict in one statement instead:
`insertIgnore` for idempotent inserts (see `ItemRepository.create`), `upsert` for
replace-or-create (see `UserSettingsRepository.save`).

### Schema migrations (Flyway)

The schema is owned by versioned SQL in `server/src/main/resources/db/migration`, applied by
Flyway on startup from `DatabaseFactory`. Exposed no longer creates tables — `SchemaUtils` is
not called anywhere, so **adding a table object is not enough**.

To change the schema:

1. Add `V<n>__<description>.sql` in `db/migration`, numbered one above the highest existing
   version. Use `snake_case` table and column names matching the Exposed `Table("…")` names.
2. Add or update the matching Exposed `object … : Table` so the Kotlin side agrees.
3. Run `./gradlew :server:test` — the Testcontainers database is created from these
   migrations, so repository and route tests exercise the migrated schema. Add explicit schema
   metadata assertions for constraints, defaults, or indexes that behavior tests may not observe.

**Never edit an applied migration.** Flyway checksums each file and refuses to start if one
changes; correct a mistake with a new version instead.

⚠️ **Do not deploy the `buildFatJar` output.** Flyway finds its resolvers and resource types
through `META-INF/services/org.flywaydb.core.extensibility.Plugin`, which both `flyway-core`
and `flyway-database-postgresql` provide. The Ktor plugin sets `duplicatesStrategy = EXCLUDE`
on its shadow task, so the fat jar keeps only whichever copy comes first and loses
`flyway-core`'s `CoreResourceTypeProvider` — the class that recognises a file as a SQL
migration. `mergeServiceFiles()` does not help: the duplicate is dropped before the merge
transformer runs, and the Ktor plugin reconfigures the task late enough to defeat both
eager and `afterEvaluate` overrides.

Deploy the `installDist` / `distTar` distribution instead (what the `Dockerfile` uses). It
keeps dependencies as separate jars, so service discovery behaves exactly as it does under
`:server:run` and `:server:test`. `failOnMissingLocations` and `validateMigrationNaming` in
`DatabaseFactory` make a fat jar fail loudly at startup rather than silently serving an empty
schema, but the jar still cannot migrate.

### Running tests

`:server:test` starts a real PostgreSQL container via Testcontainers (`TestDatabase`), so a
**running Docker daemon is required**. Test classes call `TestDatabase.ensureReady()` in an
`init` block; add that to any new test class that touches the database. The suite shares one
database and isolates cases with unique emails and generated ids.

**Testcontainers must stay on 2.x.** The 1.x line requests Docker API v1.32, and Docker
Engine 29 raised its minimum to v1.40 — it rejects older clients with an HTTP 400 that
Testcontainers reports as the much less helpful "Could not find a valid Docker environment".
2.0.2 moved the default to v1.44. Note that module coordinates gained a `testcontainers-`
prefix in 2.x (`org.testcontainers:testcontainers-postgresql`), and `PostgreSQLContainer`
moved to `org.testcontainers.postgresql` and is no longer self-generic.

### Database Schema

```mermaid
erDiagram
    USERS {
        int id PK
        string email UK
        string password_hash
        string display_name
        boolean is_verified
        string otp_code
        long otp_expires_at
    }
    ITEMS {
        string id PK "UUID"
        int user_id FK
        string kind
        string name
        string category
        long price_cents
        string currency "default: EUR"
        long purchased_on
        long archived_at
        long deleted_at
        long created_at
        long updated_at
    }
    ITEM_EVENTS {
        string id PK "UUID"
        string item_id FK
        string type
        long occurred_at
        long cost_cents
        string note
        long created_at
        long deleted_at
    }
    USER_SETTINGS {
        int user_id PK, FK
        string currency "EUR | USD | CUSTOM"
        string custom_currency "max 12 chars"
        string tool_basis "DAY | WEEK | MONTH | YEAR"
        long updated_at
        bytes profile_picture "nullable, JPEG/PNG, max PROFILE_PICTURE_MAX_BYTES"
        string profile_picture_type "image/jpeg | image/png"
    }
    USERS ||--o| USER_SETTINGS : "user_id (CASCADE)"
    USERS ||--o{ ITEMS : "user_id (CASCADE)"
    ITEMS ||--o{ ITEM_EVENTS : "item_id (CASCADE)"
```

**Key Design Notes:**

- **users.id** auto-increments; used as FK in items and (indirectly) item_events.
- **items.id** is a client-generated UUID string (36 chars) to prevent duplicates on retried creates after flaky networks. All FKs from item_events cascade on delete.
- **item_events** uses a single table with a `type` discriminator (wear/wash/use/repair/etc.) to calculate cost-per-use and cost-per-month without per-kind counter columns on items.
- **user_settings** has one row per user, created with the defaults (EUR, MONTH) in the same transaction as the user by `UserRepository.create` (V2 backfills older users); `GET /api/settings` returns defaults if a row is missing and `PUT /api/settings` replaces the whole set (upsert). The DTO and option enums live in `core` (`SettingsModels.kt`).
- **Profile picture** lives on the `user_settings` row (`profile_picture`, `profile_picture_type`). `GET`/`PUT`/`DELETE /api/settings/profile-picture` move the raw bytes (404 when none). The server detects JPEG/PNG from the file signature, rejects other data with 415 and bodies over `PROFILE_PICTURE_MAX_BYTES` with 413. Only the signature is checked, not that the rest decodes as an image (the client falls back to initials if decoding fails). The body is read with a bounded read of `PROFILE_PICTURE_MAX_BYTES + 1` bytes (never `receive<ByteArray>()`), so chunked or undeclared-length bodies cannot exhaust memory; the remaining input is cancelled on 413. `UserSettingsRepository.find` selects only the three settings columns so the picture blob is not read on `GET /api/settings`. `saveProfilePicture` upserts excluding the settings columns, so uploading never resets saved settings and saving settings never clears the picture.
- **Soft deletes:** items and item_events have `deleted_at` columns; queries should filter `WHERE deleted_at IS NULL` when appropriate.
- **Indices:** `items(user_id)` enables fast per-user queries; `item_events(item_id, occurred_at)` enables efficient cost calculations and event history lookups.

## Testing

Use `testApplication { … }` from `ktor-server-test-host`.

```kotlin
@Test
fun testMyEndpoint() = testApplication {
    application { module() }
    val response = client.get("/api/v1/my-endpoint")
    assertEquals(HttpStatusCode.OK, response.status)
}
```

```shell
# Run all server tests
./gradlew :server:test

# Run the server locally
./gradlew :server:run
# → http://0.0.0.0:8080
```

## Dependencies

Add all server dependencies via `gradle/libs.versions.toml`.
Never hard-code version strings in `server/build.gradle.kts`.
Use the `ktor-*` library aliases already defined in the version catalog.
