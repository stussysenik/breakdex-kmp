# Decision Ledger

Statuses: `proposed | contested | agreed`. Only the user promotes to `agreed`.
Inherited rows were agreed in the Flutter ancestor and carry forward unless the
user reopens them here.

| # | Decision | Status | User's position | Claude's rec (conf.) |
|---|----------|--------|-----------------|----------------------|
| I1 | Atom model: move → combo → set; counts are metadata on atoms | agreed (inherited 2026-07-08) | locked in ancestor | keep (1.0) |
| I2 | Backend: Appwrite, same live deployment as Flutter app | agreed (inherited 2026-07-05) | locked in ancestor | keep — co-existence requires one deployment (0.95) |
| I3 | Sync: record-level LWW + tombstones + dirty-guard; no CRDTs; no E2EE | agreed (inherited) | locked in ancestor | keep (0.95) |
| I4 | reviewEvents append-only; fsrsCards derived server-side, never pushed | agreed (inherited) | locked in ancestor | keep — this is what makes multi-client FSRS safe (1.0) |
| I5 | Media: bytes-preserved, name-preserved, content-addressed, two-copy guard; bytes never in sync contract | agreed (inherited) | locked in ancestor | keep (1.0) |
| I6 | Monetization: invites → tier+cohort; one-time $4.20/$6.99/$9.99; fail-open gate | agreed (inherited) | locked in ancestor | keep (0.9) |
| D1 | Shared core in Kotlin Multiplatform: domain, store, sync, FSRS, machines in `commonMain`; frontends are app shells | agreed 2026-07-28 | user directive ("lean into the power of KMP") | (1.0) |
| D2 | iOS shell: **SwiftUI over shared core** (XCFramework + SKIE), not Compose MP | agreed 2026-07-28 | user directive ("as native as it can be") | SwiftUI — pre-empts falsifier #3 instead of waiting for it; costs a Swift-export seam in `kernel` (1.0) |
| D3 | Local store: SQLDelight (common schema, drivers per platform: Android/native/Wasm) | agreed 2026-07-28 (decide-veto: build mechanics) | — | SQLDelight — the only credible common-code SQL on all three targets (0.9) |
| D4 | Protocol `sync.v1` pinned from the live Appwrite payload schemas; additive-only evolution; golden fixtures recorded from the Flutter client | agreed 2026-07-28 (decide-veto: process) | — | pin from live truth, not from docs (0.95) |
| D5 | FSRS: Kotlin implementation gate-verified against golden vectors exported from ancestor `fsrs 2.0.1`; server derivation remains authoritative | proposed | — | parity-by-vector, not parity-by-library-claim (0.9) |
| D6 | Web target: Compose Multiplatform on Kotlin/Wasm, SQLDelight on OPFS-backed driver; visible degradation where a seam is absent | proposed | — | Wasm-first; fall back to read-first mirror if falsifier #4 fires (0.6) |
| D7 | KMP co-exists with Flutter indefinitely; no sunset planned in v1 | proposed | user said "co-exist" | co-existence as a permanent property, not a migration phase (0.8) |
| D8 | Networking: Ktor client; DI: manual constructor wiring (no framework) in v1 | agreed 2026-07-28 (decide-veto: tooling) | — | boring defaults; DI frameworks are not earning weight yet (0.8) |
| D10 | iOS interop: SKIE over hand-written wrappers — `StateFlow<S>` → `AsyncSequence`, sealed `Failure` → exhaustive Swift enum; `shared` exports an XCFramework | agreed 2026-07-28 (decide-veto: tooling; consequence of D2) | — | hand-rolling Flow bridges for every machine is the expensive version of this (0.85) |
| D9 | Notifications (due-card reminders) are in-scope for KMP v1 — a gap the ancestor never filled | proposed | — | small, high-value, per-shell seam (0.7) |
| D11 | Seam vocabulary: FsPaths, MediaStore, ShakeSensor, ShareSheet, SecureStore, Notifier — expect/actual classes (AppClock pattern); all actuals fail with `Failure.Unsupported` until a shell provides a real impl (shells deferred) | proposed (build mechanics) | — | match ancestor `core/platform` names; Unsupported default honors the closed-failure law (0.9) |
| D12 | Verification: Lean4 by default for pure algorithmic cores (sync convergence done; FSRS, trim, machine states queued); the proof is the machine-checked spec and the Kotlin golden-vector test is the execution oracle — **both must hold**. `formal/` proofs type-checked by `lake build`; empirical oracle by `:shared:test`. Property-fuzz (argent, eventually) covers what neither Lean nor golden vectors exhaust | proposed (build mechanics) | — | Lean4 where a crisp invariant exists (math), Kotlin tests where the oracle is runtime/behavior; argent fuzz closes the gap between the two (0.85) |
