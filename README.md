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
- **Tested A2UI Version:** Built and verified against **`androidx.a2ui` `1.0.0-alpha02`** (`a2ui-model`, `a2ui-engine`, `compose-runtime`, `compose-ui`, `material3-a2ui`).
- **Dual-Version A2UI Catalog (`v1` & `v2`):** `PropertyCard`, `PropertyComparisonTable`, `FilterRefineSheet`, `VisitRequestForm`, and `NeighborhoodChip` with granular skeleton loading, two-way data bindings, and an explicit confirmation gate (`explicitConfirmed == true`) before visit submission.
- **Deterministic Server Grounding + Client Defense-in-Depth:** Factual listing fields are hydrated exclusively from `PropertyRepository` (`:server`), while `:android:core:security` enforces HTTPS URL allowlisting (images, Coil redirects, and `openUrl` links), recursive binding & DataModel sanitization, and per-node quarantine (`SafeFallbackCard`). Notice: personal visit form inputs are handled deterministically server-side and **never** sent to the LLM.
- **Progressive SSE & Offline Replay:** Streams `createSurface` -> skeleton `updateComponents` -> hydrated `updateComponents` -> `updateDataModel` over `POST /api/v1/ui/stream`, or replays 6 deterministic `.jsonl` fixtures offline (including `malformed_attack_v2.jsonl`).
- **Friendly consumer UI:** Playful Material 3 look derived from the emerald/terracotta/slate brand palette (accent colors, Canvas mascot, match score ring, emoji-driven chips), bottom navigation (`Cerca`, `Preferiti`, `Visite`, `Profilo`) and in-app light/dark toggle.
- **Developer Mode & Educational A2UI Inspector:** The Inspector is a developer tool, hidden from the consumer UI. Enable **Profilo -> Strumenti avanzati -> Modalità sviluppatore** (or tap the mascot logo 5 times) to show the `DEV` ribbon and the floating 🧪 button. The Inspector bottom sheet offers one-tap **Modalità demo** steps and lets you toggle `v1 + v2` / `v1 only` / `Basic M3`, switch `Offline Replay` vs `Live SSE`, control replay speed (`0ms`/`250ms`/`700ms`), inspect raw JSON frames, live Data Model JSON, negotiated `ClientCapabilities`, validation/self-correction logs, and per-component recomposition counts.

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
In debug builds, `AppContainer` defaults to `OfflineReplayDataSource` and can be switched live to `Live SSE` (`http://10.0.2.2:8080`) via the **Inspector** (enable **Modalità sviluppatore** first, then tap the floating 🧪 button).

#### Physical Device (`adb reverse` & Custom Base URL)
When running Live SSE against `:server` on a physical device via USB:
```bash
adb reverse tcp:8080 tcp:8080
```
Then set `nestscout.liveBaseUrl=http://127.0.0.1:8080` in `local.properties`, or edit the **Server Live URL** directly inside the **A2UI Inspector** while in `Live SSE` mode.

---

## Live Demo Script (5-Minute Walkthrough)
Enable **Modalità sviluppatore** first (Profilo tab, or tap the mascot logo 5 times). Every step below is also available as a one-tap button in **Inspector -> Modalità demo**.

1. **Progressive Skeleton -> Hydrate:** Open **Inspector**, set replay speed to `250ms` or `700ms`, tap **Appartamenti** to show `PropertyCardV2` rendering skeletons first and hydrating in place.
2. **Two-Way Data Binding:** Toggle a favorite heart or tap **Visita** and fill the form; open **Inspector -> Data Model** to show live JSON state updates and **Ricomposizioni per componente** to show targeted recomposition.
3. **Compare & Filter Refine:** Tap **Confronta** (show `showOnlyDiff` toggle) and **Filtra** (show partial refine preserving existing criteria).
4. **Graceful Downgrade (`v1` / `Basic M3`):** Open **Inspector -> Catalogo supportato**, switch from `v1 + v2` to `v1 only` and `Basic M3`, and inspect **Capabilities** JSON.
5. **Security Quarantine & Self-Correction:** Tap the **Test sicurezza** quick preset (or select `malformed attack v2` in the Inspector). Show how empty IDs, unknown components, unsafe IP URLs, and `..` binding paths are isolated per-node while valid cards remain interactive, then check **Inspector -> Frame grezzi** and **Log**.

---

## `androidx.a2ui` Feature-to-File Map
| A2UI Feature | Where It Lives |
|---|---|
| `A2uiMessageProcessor`, `collectMessages`, `activeSurfaces`, `outboundEvents` | `android/feature/search/.../A2uiSessionHost.kt` |
| `A2uiSurface` hosting & recomposition tracking | `android/core/a2ui-catalog/.../registry/NestScoutA2uiSurfaceHost.kt` |
| Custom `A2uiComponent` (`isReady`, `Content`, `A2uiProperty`, `bindUpdater`) | `android/core/a2ui-catalog/.../components/*.kt` |
| Minimal "add your own component" example | `android/core/a2ui-catalog/.../components/NeighborhoodChipComponents.kt` |
| Material 3 Basic Catalog overrides (`Image`, `Card`, `openUrl`, disabled media) | `android/core/a2ui-catalog/.../registry/NestScoutCatalogRegistry.kt` |
| Wire-to-engine bridge (`A2uiWireEvent` <-> `A2uiServerToClientMessage`) | `android/core/a2ui-catalog/.../registry/A2uiWireBridge.kt` |
| Client defense-in-depth (URL allowlist, redirects, recursive bindings, DataModel limits) | `android/core/security/.../PayloadSanitizer.kt`, `ImageUrlAllowlist.kt`, `SafeFallbackPolicy.kt` |
| SSE progressive parser & Offline JSONL replay | `android/core/network/.../KtorSseDataSource.kt`, `OfflineReplayDataSource.kt` |
| Self-correction loop & circuit breaker (`maxRetriesPerTurn = 2`) | `android/core/network/.../UiErrorReporter.kt` |

### 4. Macrobenchmark & Baseline Profile (`:android:benchmark`)
```bash
./gradlew :android:benchmark:assembleBenchmark
```
Connect a physical Android device or emulator (API 28+) and run `:android:benchmark:connectedBenchmarkAndroidTest` to execute `NestScoutStartupBenchmark` and `NestScoutBaselineProfileGenerator`.

---

## Documentation
- [Add Your Own A2UI Component (5-Step Guide)](docs/ADD_YOUR_OWN_COMPONENT.md)
- [Development Roadmap](docs/ROADMAP.md)
- [Project Status](docs/STATUS.md)
- [ADR 001 — A2UI Contract & Capability Negotiation](docs/adr/001-a2ui-contract-and-capability-negotiation.md)
- [ADR 002 — Grounding & Client Security Boundary](docs/adr/002-grounding-and-client-security-boundary.md)
- [ADR 003 — SSE, Offline Replay & Self-Correction](docs/adr/003-sse-offline-replay-and-self-correction.md)

---

## License
Licensed under the [Apache License, Version 2.0](LICENSE).
