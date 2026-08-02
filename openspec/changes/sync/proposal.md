# Proposal: sync

> **Depends on: I3/I4 (agreed), `contract`, `store`, `kernel`. M2.**

## Why
The KMP client must sync the same account the Flutter app syncs, safely, from
day one. The engine is a client of sync.v1: offline-first, connectivity-aware,
idempotent, and honest about state. Its acceptance bar is the two-client
convergence harness — not "it uploads."

## What Changes
- **SyncBackend port** — `push(type, upserts, deletes)`, `pull(type, since)`,
  `subscribe(type)` against the Appwrite functions/realtime, mirroring the
  ancestor's contract; one Appwrite adapter behind it.
- **Engine** — outbound spool drained from SyncLog (per-entity ordering,
  clientOpId idempotency, retry with backoff, wifi-only deferral policy);
  inbound apply with record-level LWW + tombstones.
- **Dirty-guard** — while a record's editing machine is dirty, inbound updates
  for it are held and applied on save/discard; keystrokes are never clobbered.
- **Review path** — reviews go out via `reviews-append` only; derived cards come
  back inbound-only (store rule already enforces precedence).
- **Cursor state & recovery** — persisted cursors per entity type, rollback on
  failed batch, cold-start backfill, tombstone cleanup.
- **Sync status surface** — one machine exposing per-entity progress, last
  error (typed), and connectivity, for shells to render honestly.

## Dependencies
- Live Appwrite deployment credentials via shell config (never hardcoded).

## Non-goals
- No media bytes (the `media` change owns AssetStorageProvider fan-out).
- No conflict UI — LWW is silent by design; the dirty-guard is the only hold.
- No per-entity cutover flags — this client is born on sync.v1.

## Success criteria
- **Convergence gate:** harness replays interleaved fixture operations as two
  clients (recorded Flutter fixtures + live KMP engine) against a test project;
  both end states are field-identical, including tombstone and review-ledger
  outcomes. This is the co-existence falsifier's standing guard.
- Chaos gate: kill connectivity mid-batch, restart engine — no duplicate
  applies (clientOpId), no lost dirtiness, cursors resume exactly.
