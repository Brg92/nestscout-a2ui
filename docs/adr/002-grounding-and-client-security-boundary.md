# ADR 002 — Server Grounding & Client Security Boundary

- **Status:** Accepted
- **Date:** 2026-12-05
- **Modules:** `:server`, `:android:core:security`, `:android:core:a2ui-catalog`, `:android:app`

## Context
LLM-driven UI planners can hallucinate factual real-estate attributes (prices, square meters, energy classes, addresses), emit untrusted or malicious image URLs, or attempt unconfirmed side effects (such as submitting a property visit request without explicit user consent).

## Decision
Enforce a **two-sided security and grounding boundary**:
1. **Server-Side Deterministic Grounding (`:server`):**
   - `MockUiPlanner` and `HttpStructuredUiPlanner` only propose **intent, property IDs, match scores, and UI layout choices**.
   - `GroundingHydrator` hydrates all factual fields (`title`, `neighborhood`, `priceEur`, `sqm`, `rooms`, `energyClass`, `imageUrl`, `availableVisitDates`) exclusively from `PropertyRepository` (backed by `properties.json`).
   - `UrlAllowlistSanitizer` validates all outbound image URLs before serialization.
   - All LLM API credentials remain strictly on `:server` via environment variables; zero secrets exist in Android clients.
2. **Client-Side Defense-in-Depth (`:android:core:security` + `:android:app`):**
   - `ImageUrlAllowlist` enforces `https://` only, blocks embedded credentials, literal IPs, path traversal, and non-allowlisted hosts, and is wired into both `VerifiedPropertyImage` and `NestScoutCatalogRegistry`'s `openUrl` guard.
   - `PayloadSanitizer` validates incoming `A2uiWireEvent` frames, quarantines non-conforming or unknown component nodes (`RejectedComponent`) without blocking valid sibling nodes, verifies data-binding paths, and enforces `explicitConfirmed == true` on `VisitRequestSubmission`.
   - `:android:app` ships a release `network_security_config.xml` with `cleartextTrafficPermitted="false"`, allowing local HTTP (`10.0.2.2`, `localhost`, `127.0.0.1`) only in `debug` builds.

## Consequences
- Even if an external planner or compromised stream emits invalid URLs, unknown components, or unconfirmed visit mutations, the Android client isolates the offending node and keeps the rest of the surface safe and interactive.
