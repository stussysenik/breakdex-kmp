package com.breakdex.shared.sync

import com.breakdex.shared.Outcome

/**
 * In-memory [SyncBackend] — the engine's test oracle (sync task 1.1).
 *
 * Honours the sync.v1 contract semantics the real backend must, so the engine's
 * contract tests run against this fake first (tasks.md: "engine tests run against
 * a fake backend first"):
 *  - **Idempotent push** — each upsert/tombstone is keyed by `clientOpId`; re-push
 *    of the same id is a no-op (contract: "Duplicate push is a no-op").
 *  - **Record-level LWW** — an upsert wins only if its `updatedAt` is strictly
 *    greater than the stored one; an equal or earlier clock is dropped, so last
 *    writer wins and no field-merged hybrid forms.
 *  - **Tombstones** — a tombstone at T2 beats an upsert at T1 < T2; a later
 *    upsert undeletes (re-upsert wins). Deletion is never a hard delete.
 *  - **Append-only reviews** — deduped by `clientOpId`, order-preserving.
 *  - **Cursored pull** — returns records changed strictly after the cursor; an
 *    unchanged dataset repeats the cursor.
 *
 * The fake is **not** thread-safe by design: engine tests are sequential. Timestamps
 * are epoch-millis (store NOTES.md N1); the fake never sees the wire envelope.
 */
class FakeSyncBackend : SyncBackend {

  /** Stored upserts keyed by record id; value is (record, appliedClientOpId). */
  private val upserts = linkedMapOf<String, Pair<SyncRecord, String>>()

  /** Stored tombstones keyed by (id, type); value is (tombstone, appliedClientOpId). */
  private val tombstones = linkedMapOf<Pair<String, SyncEntityType>, Pair<SyncTombstone, String>>()

  /** Append-only review ledger, deduped by clientOpId. */
  private val reviews = mutableListOf<SyncRecord>()

  /** clientOpIds already applied, for idempotency. */
  private val appliedUpsertOps = mutableSetOf<String>()
  private val appliedDeleteOps = mutableSetOf<String>()
  private val appliedReviewOps = mutableSetOf<String>()

  override suspend fun push(batch: SyncBatch): Outcome<PushReceipt> {
    val upsApplied = mutableListOf<String>()
    val delApplied = mutableListOf<String>()

    for (record in batch.upserts) {
      if (!appliedUpsertOps.add(record.clientOpId)) {
        // Already applied (crash-retry): still covered by this receipt so the
        // engine can ack it, but apply nothing twice.
        upsApplied.add(record.clientOpId); continue
      }
      val existing = upserts[record.id]
      if (existing != null && existing.first.updatedAt >= record.updatedAt) {
        upsApplied.add(record.clientOpId); continue // LWW: stored is newer/equal
      }
      // A tombstone older than this upsert is superseded (undelete).
      tombstones.remove(record.id to record.type)
      upserts[record.id] = record to record.clientOpId
      upsApplied.add(record.clientOpId)
    }

    for (tombstone in batch.deletes) {
      if (!appliedDeleteOps.add(tombstone.clientOpId)) {
        delApplied.add(tombstone.clientOpId); continue
      }
      val key = tombstone.id to tombstone.type
      val existing = tombstones[key]
      if (existing != null && existing.first.deletedAt >= tombstone.deletedAt) {
        delApplied.add(tombstone.clientOpId); continue
      }
      tombstones[key] = tombstone to tombstone.clientOpId
      // A tombstone supersedes any older upsert.
      upserts.remove(tombstone.id)
      delApplied.add(tombstone.clientOpId)
    }

    return Outcome.success(PushReceipt(upsApplied, delApplied))
  }

  override suspend fun pull(type: SyncEntityType, cursor: String?): Outcome<SyncDelta> {
    val cursorAt = cursor?.toLongOrNull() ?: Long.MIN_VALUE

    val changedUpserts = upserts.values
      .filter { it.first.type == type && it.first.updatedAt > cursorAt }
      .map { it.first }
      .sortedBy { it.updatedAt }

    val changedDeletes = tombstones.values
      .filter { it.first.type == type && it.first.deletedAt > cursorAt }
      .map { it.first }
      .sortedBy { it.deletedAt }

    val nextCursor = (changedUpserts.map { it.updatedAt } + changedDeletes.map { it.deletedAt })
      .maxOrNull()
      ?.toString()
      ?: cursor ?: Long.MIN_VALUE.toString()

    return Outcome.success(SyncDelta(changedUpserts, changedDeletes, nextCursor))
  }

  override suspend fun appendReviews(events: List<SyncRecord>): Outcome<Unit> {
    for (event in events) {
      if (appliedReviewOps.add(event.clientOpId)) reviews.add(event)
    }
    return Outcome.success(Unit)
  }

  // --- Test introspection (not part of the [SyncBackend] surface) -----------

  /** Current stored upserts for [type], in insertion/LWW order. */
  fun storedUpserts(type: SyncEntityType): List<SyncRecord> =
    upserts.values.filter { it.first.type == type }.map { it.first }

  /** Current stored tombstones for [type], in order. */
  fun storedTombstones(type: SyncEntityType): List<SyncTombstone> =
    tombstones.values.filter { it.first.type == type }.map { it.first }

  /** The append-only review ledger (deduped, order-preserving). */
  fun reviewLedger(): List<SyncRecord> = reviews.toList()

  /** All stored upserts (used for cross-type cold-start assertions). */
  fun allUpserts(): List<SyncRecord> = upserts.values.map { it.first }
}
