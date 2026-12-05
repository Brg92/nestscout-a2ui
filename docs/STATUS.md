# NestScout A2UI — Project Status

**Last Updated:** 2026-12-05  
**Active Branch (`main` HEAD):** `22f8c04`  
**Repository:** `https://github.com/Brg92/nestscout-a2ui`

---

## Milestone Progress

| Milestone | Status | Summary |
| :--- | :--- | :--- |
| **Milestone 1** — Scaffolding, CI & `:shared:a2ui-contract` | **Completed** | Gradle 9.6.0, Version Catalog, GitHub Actions CI, branch protection, `v1`/`v2` contracts, wire events, strict validator, JSON Schema generator, unit tests |
| **Milestone 2** — `:server` (Ktor Netty, Dataset, Grounding, SSE) | **Completed** | Ktor 3.1.3 Netty, 30-listing curated dataset, `PropertyRepository`, `GroundingHydrator`, `UrlAllowlistSanitizer`, `CapabilityNegotiator`, dual-mode `UiPlanner` (`A2UI_MOCK_MODE` + HTTP Structured Output), `/health`, SSE `/api/v1/ui/stream`, `/api/v1/ui/error`, 22 unit/integration tests |
| **Milestone 3** — `:android` Core (`:core:security`, `:core:network`, `:core:a2ui-catalog`) | **Completed** | `ImageUrlAllowlist`, `PayloadSanitizer`, `SafeFallbackPolicy`; `KtorSseDataSource`, `OfflineReplayDataSource` (5 deterministic `.jsonl` fixtures), `UiErrorReporter` (circuit breaker max 2 retries/turn); `NestScoutTheme` M3, `androidx.a2ui` `1.0.0-alpha02` integration, `v1`/`v2` custom composables (`PropertyCard`, `PropertyComparisonTable`, `FilterRefineSheet`, `VisitRequestForm`), 18 unit/Compose UI tests |
| **Milestone 4** — `:feature:search`, Inspector, `:app`, `:benchmark` & ADRs | **Completed** | `:android:feature:search` (`SearchController`, `SearchViewModel`, `SearchScreen`, `A2uiInspectorPanel`), `:android:app` (`NestScoutApplication`, `AppContainer`, `MainActivity`, `network_security_config`, `MainActivitySmokeTest`), `:android:benchmark` (`NestScoutStartupBenchmark`, `NestScoutBaselineProfileGenerator`, `baseline-prof.txt`), ADRs `001`–`003`, and `README.md` |

---

## Integrated Pull Requests on `main`
- **PR #1 (`15f0478`):** `chore: CI workflow and Gradle monorepo scaffolding`
- **PR #2 (`9f5a35c`):** `feat(contract): implement shared A2UI v1/v2 contracts and schema validation`
- **PR #3 (`a010dc5`):** `fix(contract): wire event envelopes, nested schemas, and submission validation`
- **PR #4 (`310e348`):** `docs: add roadmap, project status, and parallel work guide`
- **PR #5 (`a7ff425`):** `chore(server): scaffold :server module, Ktor dependencies, and /health`
- **PR #6 (`aa55fa6`):** `feat(server): add curated dataset, PropertyRepository, and grounding layer`
- **PR #7 (`bea0a85`):** `feat(server): implement dual-mode UI planner (A2UI_MOCK_MODE and HTTP Structured Output)`
- **PR #8 (`4025de6`):** `feat(server): expose SSE /api/v1/ui/stream, /api/v1/ui/error, and integration tests`
- **PR #9 (`2b2be99`):** `docs(status): update STATUS.md for Milestone 2 completion`
- **PR #10 (`c92c7ba`):** `feat(android-security): add :android:core:security with URL allowlist, payload sanitizer, and fallback policy`
- **PR #11 (`ab9fb10`):** `feat(android-network): implement SSE stream data source, JSONL offline replay, and error circuit breaker`
- **PR #12 (`a18455d`):** `feat(android-catalog): scaffold :android:core:a2ui-catalog, NestScoutTheme M3, and catalog registry`
- **PR #13 (`5f5279c`):** `feat(android-catalog): implement v1/v2 custom A2UI composables and deterministic UI tests`
- **PR #14 (`9c259ce`):** `docs(status): update STATUS.md for Milestone 3 completion`
- **PR #15 (`3525af0`):** `feat(android-feature-search): implement search orchestration and A2UI Inspector`
- **PR #16 (`29cfb4d`):** `feat(android-app): add :android:app shell, AppContainer DI, and MainActivity smoke test`
- **PR #17 (`22f8c04`):** `feat(android-benchmark): add :android:benchmark Macrobenchmark, BaselineProfileRule, and baseline-prof.txt`

---

## Verified Checks
- `./gradlew check --no-daemon`: **PASSED** (59 total tests: 13 in `:shared:a2ui-contract` + 22 in `:server` + 5 in `:android:core:security` + 5 in `:android:core:network` + 8 Compose/A2UI UI tests in `:android:core:a2ui-catalog` + 5 unit/UI tests in `:android:feature:search` + 1 Robolectric smoke test in `:android:app`, plus Android Lint across all Android modules)
- `./gradlew :android:benchmark:assembleBenchmark --no-daemon`: **PASSED**
- GitHub Actions `CI/Build and Test`: **PASSED** on all merged PRs (`#1`–`#17`).
