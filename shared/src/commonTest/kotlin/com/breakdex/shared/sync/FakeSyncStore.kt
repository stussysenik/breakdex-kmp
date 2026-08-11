package com.breakdex.shared.sync

import com.breakdex.shared.Outcome
import kotlin.concurrent.Volatile

/**
 * In-memory [SyncStore] — the engine's persistence oracle (sync NOTES.md D1).
 *
 * Holds the dirty outbound queue, the locally-applied inbound state, per-type
 * cursors, and acks. It owns the compare-then-write LWW (store NOTES.md N2): an
 * inbound record wins only if its `updatedAt` is strictly greater than the stored
 * one. Tombstones interleave with upserts (a later upsert undeletes, a later
 * tombstone supersedes) exactly as the contract requires, so the engine's inbound
 * tests are meaningful.
 *
 * Not thread-safe by design — engine tests are sequential.
 */
open class FakeSyncStore : SyncStore {

  /** Dirty outbound queue. `clientOpId` is the idempotency key (sync NOTES.md D2). */
  private val pendingUpserts = mutableListOf<SyncRecord>()
  private val pendingDeletes = mutableListOf<SyncTombstone>()

  /** Locally-applied inbound state (LWW). */
  private val applied = linkedMapOf<String, SyncRecord>()
  private val appliedTombstones = linkedMapOf<String, SyncTombstone>()

  /** Per-type cursors; absent == cold start. */
  private val cursors = mutableMapOf<SyncEntityType, String>()

  /** When true, `ack()` fails — models a crash between push and ack (task 2.1). */
  @Volatile var ackShouldFail: Boolean = false

  /** Queue seeding (tests call before syncOnce). */
  fun seedPending(upserts: List<SyncRecord> = emptyList(), deletes: List<SyncTombstone> = emptyList()) {
    pendingUpserts.addAll(upserts)
    pendingDeletes.addAll(deletes)
  }

  override suspend fun pendingBatch(): SyncBatch =
    SyncBatch(pendingUpserts.toList(), pendingDeletes.toList())

  override suspend fun ack(appliedUpserts: List<String>, appliedDeletes: List<String>): Outcome<Unit> {
    if (ackShouldFail) return Outcome.failure(com.breakdex.shared.Failure.Storage("crash before ack"))
    pendingUpserts.removeAll { it.clientOpId in appliedUpserts }
    pendingDeletes.removeAll { it.clientOpId in appliedDeletes }
    return Outcome.success(Unit)
  }

  override open suspend fun apply(record: SyncRecord): Outcome<Boolean> {
    val existing = applied[record.id]
    if (existing != null && existing.updatedAt >= record.updatedAt) {
      return Outcome.success(false) // stale: stored is newer/equal
    }
    // A later upsert undeletes an older tombstone.
    appliedTombstones.remove(record.id)
    applied[record.id] = record
    return Outcome.success(true)
  }

  override open suspend fun applyTombstone(tombstone: SyncTombstone): Outcome<Boolean> {
    val existing = appliedTombstones[tombstone.id]
    if (existing != null && existing.deletedAt >= tombstone.deletedAt) {
      return Outcome.success(false)
    }
    appliedTombstones[tombstone.id] = tombstone
    applied.remove(tombstone.id) // tombstone supersedes the upsert
    return Outcome.success(true)
  }

  override suspend fun cursor(type: SyncEntityType): String? = cursors[type]

  override suspend fun saveCursor(type: SyncEntityType, cursor: String): Outcome<Unit> {
    cursors[type] = cursor
    return Outcome.success(Unit)
  }

  // --- Test introspection --------------------------------------------------------

  /** Applied upserts by type, in LWW order. */
  fun appliedUpserts(type: SyncEntityType): List<SyncRecord> =
    applied.values.filter { it.type == type }

  fun appliedTombstones(type: SyncEntityType): List<SyncTombstone> =
    appliedTombstones.values.filter { it.type == type }

  fun isPendingEmpty(): Boolean = pendingUpserts.isEmpty() && pendingDeletes.isEmpty()

  fun pendingCount(): Int = pendingUpserts.size + pendingDeletes.size
}
