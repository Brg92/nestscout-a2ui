# ADR 003 — Progressive SSE Streaming, Offline JSONL Replay & Error Self-Correction

- **Status:** Accepted
- **Date:** 2026-12-05
- **Modules:** `:server`, `:android:core:network`, `:android:feature:search`, `:android:benchmark`

## Context
Real-time generative UI requires progressive rendering (surface creation, granular skeletons, hydrated components, and initial data model) while remaining resilient to network unavailability, slow LLM responses, and component validation/rendering errors.

## Decision
1. **Progressive SSE & `A2uiStreamDataSource` Abstraction:**
   - `:server` exposes `POST /api/v1/ui/stream` (`text/event-stream`) emitting `createSurface`, skeleton `updateComponents`, hydrated `updateComponents`, and `updateDataModel` frames.
   - `:android:core:network` defines `fun interface A2uiStreamDataSource` with two implementations:
     - `KtorSseDataSource`: incremental `ByteReadChannel` SSE reader.
     - `OfflineReplayDataSource`: deterministic `.jsonl` fixture player (`assets/replay/*.jsonl`) supporting all 5 core scenarios (`search_v2_progressive`, `search_v1_downgrade`, `comparison_v2`, `filter_refine_v2`, `visit_request_v2`).
2. **Self-Correction Loop with Circuit Breaker (`UiErrorReporter` + `SafeFallbackPolicy`):**
   - Rejected components or `A2uiClientErrorMessage` events are reported to `POST /api/v1/ui/error` (or `OfflineUiErrorTransport` in offline mode).
   - `UiErrorReporter` enforces a strict per-turn circuit breaker (`MAX_RETRIES_PER_TURN = 2`), after which `SafeFallbackPolicy` replaces the node in-place with `SafeFallbackCard` (`SafeFallbackA2uiComponent`).
3. **Zero-Network Testing & Benchmarking:**
   - `OfflineReplayDataSource` powers Robolectric Compose UI tests, the live **A2UI Inspector** switch, and `:android:benchmark` (`MacrobenchmarkRule` + `BaselineProfileRule`) without requiring a live server or API key.

## Consequences
- The entire monorepo is runnable, testable, and benchmarkable offline with deterministic results, while supporting seamless switching to a live Ktor + LLM backend.
