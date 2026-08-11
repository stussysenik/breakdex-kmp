# Notes: sync (M2)

## D1 — Engine is entity-agnostic over a `SyncStore` seam
The `SyncEngine` orchestrates outbound/inbound/cursors/status for the whole
closed entity set, but knows nothing about SQL. It depends on two seams:

- `SyncBackend` (built) — the transport boundary (push/pull/appendReviews).
- `SyncStore` (M2) — persistence: the dirty outbound queue (`pendingSyncRecords`,
  which encodes each dirty entity via its codec and stamps the persisted
  `clientOpId`), inbound LWW compare-then-write (`apply`/`applyTombstone`),
  per-type cursor get/set, and ack.

This keeps the engine fully unit-testable against in-memory fakes for BOTH
seams (`FakeSyncBackend` + `FakeSyncStore`), so the engine logic — ordering,
crash-retry idempotency, LWW decision, dirty-guard hold/release, cursor
advancement, the status machine — is verified without a DB or network. The real
`BreakdexStore` adapter over `SyncStore` (and the `sync_log.client_op_id`
column it needs) is a separable follow-up, like the Appwrite adapter (1.2).

## D2 — clientOpId minted per logical edit, persisted, reused on retry
`clientOpId` is minted (UUID) when a sync-log row is first written and
**regenerated on each re-edit** (each `markDirty` update). It rides with the row
so crash-retry reuses the *current* one (idempotent), while a fresh edit gets a
fresh id (so two distinct edits both apply). The codec's hardcoded
`"backfill:..."` ids are placeholders the engine overrides with the persisted
op id. The `sync_log` table therefore needs a `client_op_id` column (real-store
adapter follow-up).

## D3 — Reviews route through `appendReviews`, not `push`
The contract gives reviews a dedicated `reviews-append` endpoint. The engine
partitions `pendingSyncRecords()` by type: `REVIEW_EVENT` goes to
`backend.appendReviews`, everything else to `backend.push`. One dirty queue,
engine routes by type — no second queue.
