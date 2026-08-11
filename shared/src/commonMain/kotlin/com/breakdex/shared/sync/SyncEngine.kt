package com.breakdex.shared.sync

import com.breakdex.shared.Failure
import com.breakdex.shared.Outcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Entity-agnostic sync orchestration (sync tasks 2.1–2.5). The engine knows nothing
 * about SQL, HTTP, or the domain: it drains the dirty outbound queue via [SyncStore],
 * routes review events to `appendReviews` (sync NOTES.md D3), pulls per-type deltas,
 * applies inbound LWW with a dirty-guard, advances cursors, and exposes one honest
 * status machine.
 *
 * Everything here is unit-tested against [FakeSyncBackend] + a [FakeSyncStore], so the
 * engine logic — ordering, crash-retry idempotency, the LWW decision, dirty-guard
 * hold/release, cursor advancement, rollback, and the status machine — is verified
 * without a DB or network (sync NOTES.md D1).
 */
class SyncEngine(
  private val backend: SyncBackend,
  private val store: SyncStore,
) {

  private val _status = MutableStateFlow(SyncStatus.initial())
  val status: StateFlow<SyncStatus> = _status.asStateFlow()

  /** Ids whose edit machine is currently dirty — inbound updates for these are held. */
  private val editing = linkedSetOf<String>()
  private val heldUpserts = mutableMapOf<String, MutableList<SyncRecord>>()
  private val heldTombstones = mutableMapOf<String, MutableList<SyncTombstone>>()

  /**
   * One full sync cycle (sync-engine spec "Offline-first additive sync"): outbound
   * (push/append, ack exactly what applied) then inbound (pull/apply per type). The
   * local store is canonical — sync never mutates it except through inbound LWW.
   */
  suspend fun syncOnce(): Outcome<Unit> {
    _status.value = _status.value.copy(phase = SyncPhase.Syncing)
    val outboundPending = store.pendingBatch()
    _status.value = _status.value.copy(queued = counts(outboundPending))

    val receipt = when (val outbound = spoolOutbound()) {
      is Outcome.Failed -> {
        setStatus(phaseFor(outbound.error), counts(outboundPending), counts(outboundPending), outbound.error)
        return outbound
      }
      is Outcome.Success -> outbound.value
    }
    val acked = store.ack(receipt.appliedUpserts, receipt.appliedDeletes)
    if (acked is Outcome.Failed) {
      setStatus(phaseFor(acked.error), counts(outboundPending), counts(outboundPending), acked.error)
      return acked
    }

    val inbound = pullInbound()
    val stillPending = store.pendingBatch()
    if (inbound is Outcome.Failed) {
      setStatus(phaseFor(inbound.error), counts(stillPending), emptyMap(), inbound.error)
      return inbound
    }
    setStatus(SyncPhase.Idle, counts(stillPending), emptyMap(), null)
    return inbound
  }

  // ── Outbound (task 2.1) ──────────────────────────────────────────────────────

  /**
   * Drain the dirty queue, route reviews to `appendReviews` and everything else to
   * `push` (sync NOTES.md D3). Each record already carries its persisted
   * `clientOpId` (sync NOTES.md D2), so a crash between push and ack re-pushes the
   * same id and the backend applies nothing twice — crash-retry idempotency.
   */
  private suspend fun spoolOutbound(): Outcome<PushReceipt> {
    val batch = store.pendingBatch()
    val (reviews, rest) = batch.upserts.partition { it.type == SyncEntityType.REVIEW_EVENT }

    var receipt = PushReceipt()
    if (rest.isNotEmpty() || batch.deletes.isNotEmpty()) {
      when (val r = backend.push(SyncBatch(rest, batch.deletes))) {
        is Outcome.Failed -> return r
        is Outcome.Success -> receipt = r.value
      }
    }
    if (reviews.isNotEmpty()) {
      when (val r = backend.appendReviews(reviews)) {
        is Outcome.Failed -> return r
        is Outcome.Success -> receipt = receipt.copy(
          appliedUpserts = receipt.appliedUpserts + reviews.map { it.clientOpId },
        )
      }
    }
    return Outcome.success(receipt)
  }

  // ── Inbound (tasks 2.2, 2.3, 2.4) ────────────────────────────────────────────

  /**
   * Pull + apply every entity type from its persisted cursor. Records whose edit
   * machine is dirty are held (dirty-guard) instead of applied. The cursor advances
   * only after a whole delta applies, so a partial failure rolls back to the prior
   * cursor and re-pull is safe. Cold start (all cursors null) backfills every type.
   */
  private suspend fun pullInbound(): Outcome<Unit> {
    var last: Outcome<Unit> = Outcome.success(Unit)
    for (type in SyncEntityType.entries) {
      val cursor = store.cursor(type)
      when (val pulled = backend.pull(type, cursor)) {
        is Outcome.Failed -> return pulled
        is Outcome.Success -> {
          val delta = pulled.value
          for (record in delta.upserts) {
            if (editing.contains(record.id)) {
              heldUpserts.getOrPut(record.id) { mutableListOf() }.add(record)
            } else {
              val applied = store.apply(record)
              if (applied is Outcome.Failed) return applied
            }
          }
          for (tombstone in delta.deletes) {
            if (editing.contains(tombstone.id)) {
              heldTombstones.getOrPut(tombstone.id) { mutableListOf() }.add(tombstone)
            } else {
              val applied = store.applyTombstone(tombstone)
              if (applied is Outcome.Failed) return applied
            }
          }
          delta.cursor?.let { store.saveCursor(type, it) }
          last = Outcome.success(Unit)
        }
      }
    }
    return last
  }

  // ── Dirty-guard (task 2.2) ───────────────────────────────────────────────────

  /**
   * Mark [id] as being edited. Inbound updates for it are held, never applied
   * mid-edit (sync-engine spec "Keystrokes never clobbered").
   */
  fun beginEdit(id: String) {
    editing.add(id)
  }

  /**
   * Release an edit. On discard the held inbound updates apply; on save they are
   * dropped because the local write carries a later `updatedAt` and wins per LWW.
   */
  suspend fun endEdit(id: String, discarded: Boolean): Outcome<Unit> {
    editing.remove(id)
    if (!discarded) {
      heldUpserts.remove(id)
      heldTombstones.remove(id)
      return Outcome.success(Unit)
    }
    heldUpserts.remove(id)?.forEach { r ->
      val a = store.apply(r)
      if (a is Outcome.Failed) return a
    }
    heldTombstones.remove(id)?.forEach { t ->
      val a = store.applyTombstone(t)
      if (a is Outcome.Failed) return a
    }
    return Outcome.success(Unit)
  }

  // ── Status (task 2.5) ────────────────────────────────────────────────────────

  private fun setStatus(
    phase: SyncPhase,
    queued: Map<SyncEntityType, Int>,
    failed: Map<SyncEntityType, Int>,
    failure: Failure?,
  ) {
    _status.value = SyncStatus(phase, queued, failed, failure)
  }

  private fun phaseFor(failure: Failure): SyncPhase =
    if (failure is Failure.Network) SyncPhase.AwaitingConnectivity else SyncPhase.Idle

  private fun counts(batch: SyncBatch): Map<SyncEntityType, Int> {
    val map = mutableMapOf<SyncEntityType, Int>()
    for (r in batch.upserts) map[r.type] = (map[r.type] ?: 0) + 1
    for (t in batch.deletes) map[t.type] = (map[t.type] ?: 0) + 1
    return map
  }
}

/** The single honest status machine (sync-engine spec "Honest sync status"). */
data class SyncStatus(
  val phase: SyncPhase,
  val queued: Map<SyncEntityType, Int>,
  val failed: Map<SyncEntityType, Int>,
  val lastFailure: Failure?,
) {
  companion object {
    fun initial() = SyncStatus(SyncPhase.Idle, emptyMap(), emptyMap(), null)
  }
}

enum class SyncPhase { Idle, Syncing, AwaitingConnectivity }
