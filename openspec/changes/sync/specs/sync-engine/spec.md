# Client sync engine

## ADDED Requirements

### Requirement: Offline-first additive sync
The engine SHALL treat the local store as canonical and sync as additive: every
feature works with sync disabled or unreachable, and enabling sync SHALL never
mutate local data except through normal inbound LWW application.

#### Scenario: Engine off
- **WHEN** no account is signed in
- **THEN** no engine work runs, no network is touched, and SyncLog dirtiness simply accumulates

### Requirement: Idempotent outbound spool
Outbound operations SHALL drain from SyncLog in per-entity causal order, each
carrying a persisted `clientOpId` minted once per logical operation and reused
across retries. A batch failure SHALL leave dirtiness intact; success SHALL
clear exactly the rows the batch covered.

#### Scenario: Retry after crash
- **WHEN** the app crashes after a push is sent but before SyncLog is cleared, then restarts and re-pushes
- **THEN** the backend applies nothing twice and the row ends `synced = true`

### Requirement: Inbound LWW with dirty-guard
Inbound upserts and tombstones SHALL apply record-level LWW per sync.v1 — except
records whose editing machine is currently dirty: those SHALL be held and
applied on save or discard, never mid-edit.

#### Scenario: Keystrokes never clobbered
- **WHEN** an inbound update for a combo arrives while its edit machine is dirty
- **THEN** the edit surface is untouched; on discard the held update applies; on save the local write (with a later `updatedAt`) wins per LWW

### Requirement: Review events out, derived cards in
Committing a review SHALL enqueue exactly one append via `reviews-append`;
`fsrsCard` records SHALL flow inbound only. Pending review appends SHALL survive
restarts and network loss without reordering per entity.

#### Scenario: Two-client drill day
- **WHEN** the user drills on Flutter in the morning and on KMP in the evening, both offline at review time
- **THEN** after both sync, the server ledger holds all events, and both clients converge on the same derived card

### Requirement: Cursored catch-up with rollback
Per-entity cursors SHALL persist locally; a partially applied pull SHALL roll
back to the prior cursor so re-pull is safe. Cold start (empty store, existing
account) SHALL backfill every entity type to a complete, consistent library.

#### Scenario: Cold start equals ancestor state
- **WHEN** a fresh KMP install signs into an account with an existing Flutter-written library
- **THEN** after backfill the local store matches the fixture expectation for that account field-for-field

### Requirement: Honest sync status
The engine SHALL expose one status machine: per-entity progress, queued/failed
counts, typed last failure, and connectivity/deferral state (e.g. waiting for
wifi). It SHALL never report success it did not observe.

#### Scenario: Failure is named
- **WHEN** a push fails with an auth error
- **THEN** status shows the typed failure and the affected entity counts — not a spinner, not silent retry forever
