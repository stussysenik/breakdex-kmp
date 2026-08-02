# KMP kernel

## ADDED Requirements

### Requirement: Shared core owns all product logic
All domain types, state machines, store access, sync, and FSRS code SHALL live in
`shared/commonMain`. A platform sourceset or shell module SHALL contain only
expect/actual seam implementations, chrome, and wiring. The layout gate SHALL
fail if a shell file references a domain type beyond the seam interfaces.

#### Scenario: Layout gate
- **WHEN** a file under `androidApp/` imports a domain entity type directly rather than a machine's state
- **THEN** `verify_kernel.sh` exits non-zero naming the file

### Requirement: Machine runtime with pure transitions
The kernel SHALL provide `Machine<S, E>` where `S` and `E` are sealed types, the
transition is a pure function `(S, E) -> S + declared effects`, and current state
is exposed as an immutable `StateFlow<S>`. Effects execute behind injected
adapters; a transition SHALL never perform I/O.

#### Scenario: Impossible event is inert and visible
- **WHEN** an event arrives that the current state does not handle
- **THEN** state is unchanged and the machine records the ignored event for diagnostics — no crash, no silent partial mutation

### Requirement: Closed failure algebra
All fallible kernel and module APIs SHALL return typed results carrying one
sealed `Failure` hierarchy. Exceptions SHALL NOT cross module boundaries; a seam
actual that lacks platform support fails with `Failure.Unsupported` rather than
throwing or faking success.

#### Scenario: Unsupported seam degrades visibly
- **WHEN** the web actual for a native-only seam is invoked
- **THEN** the caller receives `Failure.Unsupported` and can render an honest degraded surface — never a fake success

### Requirement: Canonical serialization
The kernel SHALL provide canonical JSON encoding (stable field order, explicit
nulls policy) for every protocol payload, with unknown-field passthrough
preserved per sync.v1. Contract fixtures SHALL round-trip byte-stable.

#### Scenario: Fixture round-trip
- **WHEN** every fixture in `protocol/fixtures/sync.v1/` is decoded and re-encoded
- **THEN** output bytes equal input bytes for all fixtures

### Requirement: Swift-consumable export surface
`shared` SHALL publish an XCFramework with SKIE applied such that every public
API the iOS shell needs is usable from Swift without a hand-written bridge.
`StateFlow<S>` SHALL surface as an `AsyncSequence`, and sealed hierarchies
(`Failure`, machine states, machine events) SHALL surface as Swift enums that
switch exhaustively. Suspend functions SHALL surface as Swift `async` throwing
functions.

#### Scenario: Exhaustive switch without a default arm
- **WHEN** the Swift smoke target switches over a value of the exported `Failure` type covering every case
- **THEN** it compiles with no `default:` arm — proving the hierarchy crossed the boundary closed, not flattened to a base class

#### Scenario: Machine observed from Swift
- **WHEN** the Swift smoke target drives the toy machine and iterates its state with `for await`
- **THEN** it observes the same state sequence the Kotlin test asserts, with no callback or wrapper type authored in `iosApp/`

### Requirement: Injectable time
Domain and machine code SHALL obtain time exclusively through `AppClock`. A grep
gate SHALL prove no direct system-clock call inside `shared/commonMain` outside
the `AppClock` actual itself.

#### Scenario: Deterministic tests
- **WHEN** a test injects a fixed clock and replays a review sequence
- **THEN** all derived timestamps and FSRS due dates are reproducible byte-for-byte
