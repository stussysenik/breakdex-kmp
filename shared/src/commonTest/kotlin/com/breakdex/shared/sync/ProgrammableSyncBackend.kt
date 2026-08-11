package com.breakdex.shared.sync

import com.breakdex.shared.Failure
import com.breakdex.shared.Outcome
import kotlin.concurrent.Volatile

/**
 * A [SyncBackend] that delegates to [FakeSyncBackend] but can be told to fail
 * `push`/`pull` with a typed [Failure] — drives the engine's status machine (2.5)
 * and rollback (2.4) tests without a real network. LWW/idempotency/cursor logic
 * stays in the single source of truth ([FakeSyncBackend]); this only adds a failure
 * switch in front of it.
 */
class ProgrammableSyncBackend(
  private val delegate: FakeSyncBackend = FakeSyncBackend(),
) : SyncBackend {

  @Volatile var pushFailure: Failure? = null
  @Volatile var pullFailure: Failure? = null

  override suspend fun push(batch: SyncBatch): Outcome<PushReceipt> {
    pushFailure?.let { return Outcome.failure(it) }
    return delegate.push(batch)
  }

  override suspend fun pull(type: SyncEntityType, cursor: String?): Outcome<SyncDelta> {
    pullFailure?.let { return Outcome.failure(it) }
    return delegate.pull(type, cursor)
  }

  override suspend fun appendReviews(events: List<SyncRecord>): Outcome<Unit> =
    delegate.appendReviews(events)

  // --- Seeding & introspection (delegate through) -------------------------------

  /** Seed a record as if another client pushed it, so a later pull returns it. */
  suspend fun seedUpsert(record: SyncRecord) {
    delegate.push(SyncBatch(upserts = listOf(record)))
  }

  fun storedUpserts(type: SyncEntityType): List<SyncRecord> = delegate.storedUpserts(type)
  fun reviewLedger(): List<SyncRecord> = delegate.reviewLedger()
  fun allUpserts(): List<SyncRecord> = delegate.allUpserts()
}
