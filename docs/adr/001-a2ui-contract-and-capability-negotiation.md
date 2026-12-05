# ADR 001 — A2UI Contract Versioning & Capability Negotiation

- **Status:** Accepted
- **Date:** 2026-12-05
- **Modules:** `:shared:a2ui-contract`, `:server`, `:android:core:a2ui-catalog`

## Context
Generative UI systems evolve over time as new client components, two-way bindings, and progressive skeleton states are introduced. Older app versions or constrained clients must continue to render functional UIs without crashing when a backend planner emits newer catalog features.

## Decision
1. **Shared Kotlin Multiplatform/JVM Contract (`:shared:a2ui-contract`):**
   - Define explicit catalog identifiers in `A2uiCatalogIds`:
     - `BASIC_M3_CATALOG_ID` (`https://a2ui.org/specification/v0_9/standard_catalog.json`)
     - `NESTSCOUT_V1_CATALOG_ID` (`urn:nestscout:catalog:v1`)
     - `NESTSCOUT_V2_CATALOG_ID` (`urn:nestscout:catalog:v2`)
   - Define typed wire envelopes (`A2uiWireEvent`: `CreateSurface`, `UpdateComponents`, `UpdateDataModel`, `DeleteSurface`) and strict `ContractSchemaValidator` + Draft 2020-12 `ContractJsonSchemaGenerator`.
2. **Per-Request Capability Negotiation:**
   - Every `UiStreamRequest` carries `ClientCapabilities(protocolVersion, supportedCatalogIds, maxComparisonItems)`.
   - On `:server`, `CapabilityNegotiator` deterministically selects `v2` only when `NESTSCOUT_V2_CATALOG_ID` is supported, downgrades cleanly to `v1` (`NESTSCOUT_V1_CATALOG_ID`) when only `v1` is advertised, and falls back to `BASIC_M3_CATALOG_ID` otherwise.
   - On Android, `NestScoutCatalogRegistry.buildCatalogs(mode)` enforces the exact same capability boundary (`V1_AND_V2`, `V1_ONLY`, `BASIC_ONLY`) and is live-toggleable from the **A2UI Inspector**.

## Consequences
- Zero runtime guesswork: server and client share compile-time contracts and identical schema validation rules.
- Backward compatibility and graceful degradation are testable deterministically (`CatalogMode.V1_ONLY` vs `V1_AND_V2` in unit, integration, and Robolectric Compose UI tests).
