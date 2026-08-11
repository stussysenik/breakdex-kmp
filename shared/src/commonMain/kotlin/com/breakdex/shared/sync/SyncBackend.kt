package com.breakdex.shared.sync

import com.breakdex.shared.Outcome

/**
 * The sync transport seam (sync task 1.1) — the only boundary the engine talks to.
 *
 * The engine works entirely in domain terms ([SyncRecord]/[SyncTombstone],
 * epoch-millis clocks, the closed [SyncEntityType] set). This port is deliberately
 * **envelope-agnostic**: it carries no `userId`, no ISO-8601 strings, no HTTP
 * concerns. The production adapter (task 1.2) is the single place that knows the
 * sync.v1 wire envelope — it adds `userId` from the session and serialises
 * [SyncRecord.updatedAt] to an ISO-8601 string. The fake ([FakeSyncBackend]) and the
 * engine's contract tests therefore never touch the wire format, yet they exercise
 * the exact semantics the real backend must honour (idempotency on `clientOpId`,
 * record-level LWW, append-only reviews, cursored deltas).
 *
 * Four operations mirror the sync.v1 contract endpoints. Realtime subscribe is
 * intentionally absent — it is NOT PROVEN in CI (verify_sync.sh prints it), so the
 * engine polls and the shell wires realtime later.
 */
interface SyncBackend {

  /**
   * sync-push: upsert and/or tombstone a batch. Idempotent on each record's
   * `clientOpId` — pushing the same batch twice applies nothing the second time.
   */
  suspend fun push(batch: SyncBatch): Outcome<PushReceipt>

  /**
   * sync-pull: the delta of [type] records changed strictly after [cursor], plus
   * the next cursor. An unchanged dataset returns an empty delta with an equal
   * cursor. [cursor] is `null` on cold start (fetch everything).
   */
  suspend fun pull(type: SyncEntityType, cursor: String?): Outcome<SyncDelta>

  /**
   * reviews-append: append-only write of review events. Idempotent on each
   * event's `clientOpId`; never re-ordered, never tombstoned.
   */
  suspend fun appendReviews(events: List<SyncRecord>): Outcome<Unit>
}

/**
 * A causal unit of outbound change: the upserts and tombstones the engine wants
 * applied in one push. Both lists may be empty (a push of only one kind).
 */
data class SyncBatch(
  val upserts: List<SyncRecord> = emptyList(),
  val deletes: List<SyncTombstone> = emptyList(),
)

/**
 * The receipt from a successful push: the `clientOpId`s the backend actually
 * applied this call, so the engine can clear exactly those sync-log rows and no
 * others (a partial failure leaves the un-applied rows dirty for retry).
 */
data class PushReceipt(
  val appliedUpserts: List<String> = emptyList(),
  val appliedDeletes: List<String> = emptyList(),
)
