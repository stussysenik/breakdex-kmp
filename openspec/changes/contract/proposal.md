# Proposal: contract

> **Depends on: I2 (Appwrite, agreed), I3 (LWW, agreed), I4 (server-derived FSRS,
> agreed), D4 (pin from live truth, proposed). Blocks every other change — M1.**

## Why
The Flutter app and this KMP edition must co-exist against one backend, writing
the same user's library from different runtimes. Today that contract exists only
implicitly — as the Flutter client's codecs and the Appwrite table schemas. An
implicit contract breaks silently the first time a second client ships. This
change makes the contract explicit, versioned (`sync.v1`), and fixture-verified,
so the backend never needs to know which client wrote a record.

## What Changes
- **Protocol document** — `sync.v1`: the generic envelope
  `{id, userId, updatedAt, clientOpId, payload}`, per-entity payload JSON schemas
  for every synced entity type (move, combo, comboMove, deck, deckMove,
  moveNoteEntry, comboNoteEntry, reviewEvent, fsrsCard, tombstone), field-level
  LWW rules, tombstone semantics, and cursor semantics for delta pull.
- **Golden fixtures** — recorded from the live Flutter client against the live
  Appwrite deployment (project `breakdex`): one canonical JSON fixture per entity
  type per operation (push upsert, push delete, pull delta, realtime event).
  Fixtures are the executable truth; the document explains them.
- **Function contracts** — request/response shapes for `sync-push`, `sync-pull`,
  `reviews-append`, `invites-redeem`, `payments-webhook`; `appConfig` singleton
  shape (minSupportedBuild / latestBuild / featureFlags / killSwitches /
  cohortProfiles); `invites` and `entitlements` row shapes.
- **Co-existence rules as requirements** — append-only review ledger, derived
  cards never pushed, additive-only evolution, client-agnostic idempotency.
- **No backend code changes.** The live deployment is already conformant; this
  change pins it. Any discrepancy found while recording fixtures is filed as a
  NOTES.md finding and resolved in the ancestor repo, not papered over here.

## Dependencies
- Live Appwrite deployment (Frankfurt Cloud, TablesDB `breakdex`) — read access
  to record fixtures.
- Flutter ancestor codecs (`lib/core/sync/*_codec.dart`) — the source the payload
  schemas are transcribed from.

## Non-goals
- No new backend features, tables, or functions.
- No client sync engine (that is the `sync` change).
- No breaking evolution mechanism — `sync.v2` does not exist until a real need
  names it; v1 is additive-only.
- No shared/collaborative state; the protocol stays private-per-user.

## Success criteria
- A student session can implement a conformant client from the protocol document
  + fixtures alone, with zero access to the Flutter codebase.
- Round-trip gate: every fixture decodes → re-encodes byte-stable in the KMP
  serializers (once `kernel` lands) and validates against its schema.
- A recorded Flutter-written record and a KMP-written record for the same entity
  are indistinguishable to the backend (schema-validate identically).
