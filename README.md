# NestScout A2UI

Real estate apartment search showcase built with **Jetpack Compose Agent-to-UI (`androidx.a2ui`)**, **Kotlin Multiplatform/JVM shared contracts**, and a **Kotlin Ktor Netty** backend.

---

## Architecture Overview

```text
nestscout-a2ui/
├── shared/a2ui-contract/      # Pure Kotlin JVM contracts (v1/v2 catalogs, wire events, strict validator, Draft 2020-12 JSON Schema)
├── server/                    # Ktor 3.1.3 Netty backend (30-listing dataset, GroundingHydrator, CapabilityNegotiator, SSE + /error)
├── android/
│   ├── core/security/         # Client defense-in-depth (ImageUrlAllowlist, PayloadSanitizer, SafeFallbackPolicy)
│   ├── core/network/          # A2uiStreamDataSource (KtorSseDataSource + OfflineReplayDataSource .jsonl + UiErrorReporter)
│   ├── core/a2ui-catalog/     # NestScoutTheme M3, androidx.a2ui 1.0.0-alpha02 registry, v1/v2 composables & skeleton states
│   ├── feature/search/        # SearchController, SearchViewModel, SearchScreen & live A2UI Inspector panel
│   ├── app/                   # Android application shell, AppContainer DI, MainActivity & baseline-prof.txt
│   └── benchmark/             # Macrobenchmark & BaselineProfileRule targeting OfflineReplayDataSource
└── docs/
    ├── adr/                   # Architecture Decision Records (001–003)
    ├── ROADMAP.md             # Milestone plan
    └── STATUS.md              # Verified repository status
```

### Key Capabilities
- **Dual-Version A2UI Catalog (`v1` & `v2`):** `PropertyCard`, `PropertyComparisonTable`, `FilterRefineSheet`, and `VisitRequestForm` with granular skeleton loading, two-way data bindings, and an explicit confirmation gate (`explicitConfirmed == true`) before visit submission.
- **Deterministic Server Grounding + Client Defense-in-Depth:** Factual listing fields are hydrated exclusively from `PropertyRepository` (`:server`), while `:android:core:security` enforces HTTPS URL allowlisting, schema sanitization, and per-node quarantine (`SafeFallbackCard`).
- **Progressive SSE & Offline Replay:** Streams `createSurface` -> skeleton `updateComponents` -> hydrated `updateComponents` -> `updateDataModel` over `POST /api/v1/ui/stream`, or replays 5 deterministic `.jsonl` fixtures offline.
- **Live A2UI Inspector:** Built-in bottom sheet to toggle `v1 + v2` / `v1 only` / `Basic M3`, switch `Offline Replay` vs `Live SSE`, pick replay fixtures, inspect validation/self-correction logs, and monitor surface recompositions.

---

## Running Locally

### 1. Verify Entire Monorepo (Tests + Android Lint)
```bash
./gradlew check --no-daemon
```

### 2. Run the Backend (`:server`)
By default, `A2UI_MOCK_MODE=true` runs the deterministic local planner with zero API keys required:
```bash
A2UI_MOCK_MODE=true ./gradlew :server:run
```
Optional LLM Structured Output mode (credentials stay strictly on `:server` — see `.env.example`):
```bash
cp .env.example .env
# Populate A2UI_MOCK_MODE=false and your provider endpoint/key in .env
./gradlew :server:run
```
Available endpoints:
- `GET /health`
- `POST /api/v1/ui/stream` (`text/event-stream`)
- `POST /api/v1/ui/error` (self-correction loop with max 2 retries/turn)

### 3. Build & Run the Android App (`:android:app`)
```bash
./gradlew :android:app:assembleDebug
```
In debug builds, `AppContainer` defaults to `OfflineReplayDataSource` and can be switched live to `Live SSE` (`http://10.0.2.2:8080`) via the **Inspector** button in the top bar.

### 4. Macrobenchmark & Baseline Profile (`:android:benchmark`)
```bash
./gradlew :android:benchmark:assembleBenchmark
```
Connect a physical Android device or emulator (API 28+) and run `:android:benchmark:connectedBenchmarkAndroidTest` to execute `NestScoutStartupBenchmark` and `NestScoutBaselineProfileGenerator`.

---

## Documentation
- [Development Roadmap](docs/ROADMAP.md)
- [Project Status](docs/STATUS.md)
- [ADR 001 — A2UI Contract & Capability Negotiation](docs/adr/001-a2ui-contract-and-capability-negotiation.md)
- [ADR 002 — Grounding & Client Security Boundary](docs/adr/002-grounding-and-client-security-boundary.md)
- [ADR 003 — SSE, Offline Replay & Self-Correction](docs/adr/003-sse-offline-replay-and-self-correction.md)
