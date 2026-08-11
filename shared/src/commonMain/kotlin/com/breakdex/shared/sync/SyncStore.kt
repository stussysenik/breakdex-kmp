package com.breakdex.shared.sync

import com.breakdex.shared.Outcome

/**
 * The persistence seam the [SyncEngine] reads/writes (sync NOTES.md D1).
 *
 * The engine knows nothing about SQL — it asks this seam for the encoded dirty
 * outbound queue, applies inbound records, reads/writes per-type cursors, and acks
 * exactly the rows a successful push covered. The real adapter (a follow-up over
 * [com.breakdex.shared.db.BreakdexDatabase]) encodes each dirty row via its codec
 * and stamps the persisted `clientOpId` (sync NOTES.md D2); the fake
 * ([FakeSyncBackend]'s partner) holds everything in memory so the engine is fully
 * tested without a DB.
 *
 * All methods are suspend — they may touch disk. Timestamps are epoch-millis.
 */
interface SyncStore {

  /**
   * The dirty outbound queue, encoded and `clientOpId`-stamped, in causal
   * (changed_at) order. Reviews are included here; the engine routes them to
   * `appendReviews` (sync NOTES.md D3) while everything else goes to `push`.
   */
  suspend fun pendingBatch(): SyncBatch

  /**
   * Clear exactly the rows covered by the applied `clientOpId`s. A partial
   * failure passes only the ids that applied, leaving the rest dirty for retry.
   */
  suspend fun ack(appliedUpserts: List<String>, appliedDeletes: List<String>): Outcome<Unit>

  /**
   * Inbound record-level LWW apply (contract "Record-level LWW with tombstones").
   * Returns `true` if the record won and was written, `false` if it was stale
   * (an equal/newer local state exists) and dropped. The store owns the
   * compare-then-write (store NOTES.md N2) so no SQL upsert is needed.
   */
  suspend fun apply(record: SyncRecord): Outcome<Boolean>

  /** Inbound tombstone apply, same LWW semantics as [apply]. */
  suspend fun applyTombstone(tombstone: SyncTombstone): Outcome<Boolean>

  /** The persisted high-water cursor for [type], or `null` on cold start. */
  suspend fun cursor(type: SyncEntityType): String?

  /** Advance the cursor for [type] only after a delta is fully applied. */
  suspend fun saveCursor(type: SyncEntityType, cursor: String): Outcome<Unit>
}
