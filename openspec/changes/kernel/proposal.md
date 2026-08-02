# Proposal: kernel

> **Depends on: D1 (KMP shared core, agreed), D2 (SwiftUI iOS shell, agreed),
> D3 (SQLDelight, agreed), D8 (Ktor + manual DI, agreed), D10 (SKIE export,
> agreed). M1, alongside `contract`.**

## Why
Every later change assumes a shared module where domain truth lives once and
shells stay thin. The kernel is that substrate: the Gradle/KMP skeleton, the
state-machine runtime, the failure algebra, the clock, serialization, and the
expect/actual seams every platform capability flows through. Built first so no
feature change ever invents its own plumbing.

## What Changes
- **Module skeleton** — `shared/` (commonMain + androidMain/iosMain/wasmJsMain),
  `androidApp/`, `iosApp/`, `webApp/`; Kotlin toolchain, kotlinx-serialization,
  kotlinx-coroutines, Ktor client, SQLDelight plugin wired but schema-empty.
- **Swift export seam (D2/D10)** — `shared` builds an XCFramework for the three
  Apple architectures with SKIE applied, so the SwiftUI shell consumes
  `StateFlow<S>` as an `AsyncSequence` and sealed `Failure`/state types as
  exhaustive Swift enums. The export is a *kernel* contract: any public shared
  API that is unusable from Swift without a hand-written bridge is a kernel
  defect, not a shell problem.
- **Machine runtime** — a small `Machine<S, E>` over sealed states/events with
  pure transitions and effects as declared outputs, mirroring the ancestor's
  framework in Kotlin idiom (StateFlow-backed). It IS the application layer;
  UI frameworks never hold business state.
- **Failure algebra** — one sealed `Failure` hierarchy (Io, Network, Decode,
  Contract, Media, Permission, Gate) used by every module; no stringly errors,
  no exceptions crossing module boundaries.
- **Kernel primitives** — `AppClock` (injectable, no direct `now()` in domain
  code), UUID, SHA-256, canonical JSON encode (stable field order for
  round-trip gates).
- **Platform seams (expect/actual)** — declared interfaces only, no feature
  logic: SecureStore, MediaStore (import/export/thumbnail/play handles),
  ShakeSensor, ShareSheet, Notifier, FileSystem paths. Actuals may stub with
  typed `Unsupported` failures until a shell change fills them.

## Dependencies
- `contract` for the serializer round-trip gate targets (fixtures).

## Non-goals
- No domain entities, no schema, no sync logic (those are `store`/`sync`).
- No UI, no Compose dependencies in `shared/`.
- No DI framework; constructor wiring only (D8).

## Success criteria
- `./gradlew :shared:allTests` green on macOS host for all three targets.
- Contract fixtures decode → re-encode byte-stable through the canonical JSON
  encoder (the `contract` round-trip gate goes green here).
- A grep gate proves no `Clock.System`/`now()` and no Compose import inside
  `shared/commonMain` domain packages.
- `./gradlew :shared:assembleSharedXCFramework` produces a framework a Swift
  smoke target imports, observing a toy machine's state as an `AsyncSequence`
  and switching exhaustively over `Failure` with no `default:` arm.
