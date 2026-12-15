# Be-Fair

Be-Fair is application that allows you to track cost-effectiveness of your waredrobe.

## Key Features (Planned)

- **User account:** Register & Login user account.
- **Track clothes wearing & washing:** Add your clothes and track its usage.
- **Real-time Sync:** All data is synced across devices via a centralized backend.

## Tech Stack

- Kotlin Multiplatform
- Backend: [Ktor](https://ktor.io/) server (Netty)
- Profile picture picking/cropping: [ImagePickerKMP](https://klibs.io/project/ismoy/ImagePickerKMP) (no `iosX64` build, so `app/shared` targets `iosArm64` + `iosSimulatorArm64` only, so Intel-Mac simulator builds of the app are not supported; `core` still declares `iosX64` but nothing consumes it)
- Mobile UI: [Compose Multiplatform](https://www.jetbrains.com/lp/compose-multiplatform/) (Material 3), Navigation 3
- DI: Manual container (no framework)

## Project Structure

- `app/androidApp`: The entry point for the Android application.
- `app/iosApp`: The entry point for the iOS application.
- `app/shared`: Shared UI, navigation, networking, and mobile domain/data logic using Compose Multiplatform.
- `core`: The wire contract between the apps and the server — `@Serializable` DTOs, option enums, pure domain logic, and shared constants. No networking, no platform code.
- `server`: The Ktor backend server.

```mermaid
flowchart
    app/androidApp --> app/shared
    app/iosApp --> app/shared
    app/shared --> core
    server --> core
```

## Software Architecture
Follow [Clean Architecture](https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html) rules.
The design component definition follows [atomic design](https://atomicdesign.bradfrost.com/chapter-2/)

```
app/shared/
├── ui/           # Presentation — Compose screens and components (atomic design)
│   ├── atoms/        # Basic reusable UI pieces (Button, Colors, Theme, Title). Unique components.
│   ├── molecules/    # Simple groups of atoms functioning together as a unit.
│   ├── organisms/    # Complex components composed of molecules, atoms, and/or other organisms.
│   ├── templates/    # Page-level layouts that place components and define content structure (e.g. LoginTemplate).
│   └── screens/      # Specific instances of templates filled with real data (e.g. LoginScreen, HomeScreen).
├── domain/       # Use-cases (business logic)
├── data/         # Repositories and controllers
├── model/        # Model classes shared across layers
├── di/           # Dependency injection containers
└── util/         # Tools and helpers
```

## Getting Started

### Prerequisites

- Android Studio (for Android and KMP)
- Xcode (for iOS development)
- JDK 17 or higher
- Docker (for the backend database and the server test suite)

### Running the App

#### Android
1. Open the project in Android Studio.
2. Select the `app.androidApp` run configuration.
3. Click "Run".

OR run shell command:

```shell
./gradlew :app:androidApp:assembleDebug
```

#### iOS
1. Open `app/iosApp/iosApp.xcodeproj` in Xcode.
2. Select a simulator or physical device.
3. Click "Run".

#### DEV and PROD modes

The mode is fixed at build time and cannot be changed while the app runs.

| | DEV (Android `debug` / Xcode `Debug`) | PROD (Android `release` / Xcode `Release`) |
|---|---|---|
| Server | local server: `http://10.0.2.2:8080` (Android emulator), `http://localhost:8080` (iOS simulator) | production HTTPS URL |
| Cleartext HTTP | allowed (debug-only network security config / ATS local networking) | blocked |
| Minify / log stripping | off | R8 minify on, `Log.v/d/i` stripped (Android) |

Shared code reads everything from the injected `AppConfig` (`container.config`); there is no global API URL.

**Physical device against a local server (no tracked files edited):**
- Android: add `befair.apiBaseUrl=http://192.168.x.x:8080` to `local.properties` (or pass `-Pbefair.apiBaseUrl=...`).
- iOS: create the git-ignored `app/iosApp/Configuration/Local.xcconfig` with `API_BASE_URL = http:/$()/192.168.x.x:8080` (`/$()/` escapes `//` in xcconfig).

**Release build:**
- Android: `BEFAIR_PROD_API_BASE_URL=https://api.example.com ./gradlew :app:androidApp:assembleRelease`. Packaging fails if the URL is unset/placeholder or not `https://`.
- iOS: set the production URL in `app/iosApp/Configuration/Release.xcconfig` and archive the `Release` configuration. A Release app aborts at start-up if the URL is a placeholder or not `https://`.

#### Backend

The server needs a PostgreSQL database. The quickest way to get the whole stack up is Docker:

```shell
docker compose up --build
```

That starts PostgreSQL and the server together, applies the Flyway migrations on startup, and
serves `http://localhost:8080`. Database files live in the `befair-db` named volume, so they
survive `docker compose down` and image rebuilds.

To run the server from Gradle instead, start just the database and leave it listening on
`localhost:5432`, which is what the connection defaults point at:

```shell
docker compose up -d db
./gradlew :server:run
```

The server mode and its configuration come from environment variables:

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

`./gradlew :server:run` and `docker compose up` both run in DEV mode with no setup.
For Docker Compose, set `POSTGRES_DB`, `POSTGRES_USER`, and `POSTGRES_PASSWORD` in an untracked
`.env` file instead; Compose derives `DATABASE_URL`, `DATABASE_USER`, and `DATABASE_PASSWORD`
from them. `DATABASE_MAX_POOL_SIZE` is used directly in both workflows. Schema changes
go in `server/src/main/resources/db/migration` as new `V<n>__*.sql` files — see
[`server/AGENTS.md`](./server/AGENTS.md).

#### Testing
```shell
# All tests
./gradlew test

# Module tests
./gradlew :app:shared:testDebugUnitTest
./gradlew :server:test
./gradlew :core:testDebugUnitTest
```

`:server:test` starts a real PostgreSQL container through Testcontainers, so **Docker must be
running** for the server suite.

## Development Rules

For AI agents and developers:
- [AGENTS.md](/AGENTS.md) — architecture, module ownership, boundaries, and safe-edit guidelines.
- [DESIGN.md](app/shared/src/commonMain/kotlin/dev/jakubzika/befair/ui/DESIGN.md) — design system tokens (colors, typography, spacing) and component patterns.
- [PRD.md](./PRD.md) — product requirements and feature scope.
