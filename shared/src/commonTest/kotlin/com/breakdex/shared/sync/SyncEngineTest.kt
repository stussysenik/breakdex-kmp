package com.breakdex.shared.sync

import com.breakdex.shared.Failure
import com.breakdex.shared.Outcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Engine contract tests (sync-engine spec, tasks 2.1–2.5). All run against the
 * in-memory oracle pair ([ProgrammableSyncBackend] + [FakeSyncStore]) — no DB, no
 * network — so they prove the engine logic directly (sync NOTES.md D1).
 */
class SyncEngineTest {

  private fun move(id: String, updatedAt: Long, opId: String) = SyncRecord(
    id = id,
    type = SyncEntityType.MOVE,
    payload = mapOf("name" to "Windmill"),
    updatedAt = updatedAt,
    clientOpId = opId,
  )

  private fun combo(id: String, updatedAt: Long, opId: String) = SyncRecord(
    id = id,
    type = SyncEntityType.COMBO,
    payload = mapOf("name" to "Windmill → Flare"),
    updatedAt = updatedAt,
    clientOpId = opId,
  )

  private fun review(id: String, updatedAt: Long) = SyncRecord(
    id = id,
    type = SyncEntityType.REVIEW_EVENT,
    payload = mapOf("rating" to ReviewRating.GOOD.index),
    updatedAt = updatedAt,
    clientOpId = id,
  )

  // ── 2.1 Idempotent outbound spool ────────────────────────────────────────────

  @Test
  fun crashRetryIsIdempotent() = runTest {
    val backend = FakeSyncBackend()
    val store = FakeSyncStore()
    val engine = SyncEngine(backend, store)

    store.seedPending(upserts = listOf(move("m1", 1000L, "op1")))

    // Crash between push and ack: push succeeds, ack fails.
    store.ackShouldFail = true
    val first = engine.syncOnce()
    assertTrue(first.isFailure, "ack failure must surface")
    assertFalse(store.isPendingEmpty(), "row stays dirty for retry")
    assertEquals(1, backend.storedUpserts(SyncEntityType.MOVE).size, "push applied once")

    // Restart + retry: re-push the SAME clientOpId, backend applies nothing twice.
    store.ackShouldFail = false
    val second = engine.syncOnce()
    assertTrue(second.isSuccess)
    assertEquals(1, backend.storedUpserts(SyncEntityType.MOVE).size, "no double apply")
    assertTrue(store.isPendingEmpty(), "row cleared after successful ack")
  }

  @Test
  fun ackClearsExactlyTheRowsCovered() = runTest {
    val backend = FakeSyncBackend()
    val store = FakeSyncStore()
    val engine = SyncEngine(backend, store)

    store.seedPending(upserts = listOf(move("m1", 1000L, "op1"), move("m2", 2000L, "op2")))
    val result = engine.syncOnce()

    assertTrue(result.isSuccess)
    assertTrue(store.isPendingEmpty(), "both rows cleared")
    assertEquals(listOf("m1", "m2"), backend.storedUpserts(SyncEntityType.MOVE).map { it.id })
  }

  // ── 2.2 Inbound LWW with dirty-guard ─────────────────────────────────────────

  @Test
  fun inboundHoldsUpdateForDirtyEdit_AppliesOnDiscard() = runTest {
    val backend = FakeSyncBackend()
    val store = FakeSyncStore()
    val engine = SyncEngine(backend, store)

    // Another client updates combo c1 @ 2000; local edit machine is dirty.
    backend.push(SyncBatch(upserts = listOf(combo("c1", 2000L, "remote-op"))))
    engine.beginEdit("c1")

    engine.syncOnce()
    assertTrue(store.appliedUpserts(SyncEntityType.COMBO).isEmpty(), "held, not applied mid-edit")

    // Discard → held update applies.
    val discarded = engine.endEdit("c1", discarded = true)
    assertTrue(discarded.isSuccess)
    assertEquals(2000L, store.appliedUpserts(SyncEntityType.COMBO).first().updatedAt)
  }

  @Test
  fun inboundDroppedOnSave_LocalWriteWins() = runTest {
    val backend = FakeSyncBackend()
    val store = FakeSyncStore()
    val engine = SyncEngine(backend, store)

    // Remote combo @ 2000; local edit saves @ 3000 (later → wins per LWW).
    backend.push(SyncBatch(upserts = listOf(combo("c1", 2000L, "remote-op"))))
    engine.beginEdit("c1")
    engine.syncOnce()

    // Local save writes the later version directly to the store.
    store.apply(combo("c1", 3000L, "local-op"))
    val saved = engine.endEdit("c1", discarded = false)
    assertTrue(saved.isSuccess)

    val stored = store.appliedUpserts(SyncEntityType.COMBO)
    assertEquals(1, stored.size)
    assertEquals(3000L, stored.first().updatedAt, "local later write wins, remote held update dropped")
  }

  @Test
  fun inboundLwwDropsStaleUpdate() = runTest {
    val backend = FakeSyncBackend()
    val store = FakeSyncStore()
    val engine = SyncEngine(backend, store)

    // Local is newer (@ 3000); remote arrives @ 2000 → stale, dropped.
    store.apply(combo("c1", 3000L, "local-op"))
    backend.push(SyncBatch(upserts = listOf(combo("c1", 2000L, "remote-op"))))

    engine.syncOnce()
    assertEquals(3000L, store.appliedUpserts(SyncEntityType.COMBO).first().updatedAt, "stale inbound dropped")
  }

  // ── 2.3 Review events out, derived cards in ──────────────────────────────────

  @Test
  fun reviewsRouteThroughAppendReviews_NotPush() = runTest {
    val backend = FakeSyncBackend()
    val store = FakeSyncStore()
    val engine = SyncEngine(backend, store)

    store.seedPending(upserts = listOf(review("r1", 1000L), review("r2", 2000L)))
    val result = engine.syncOnce()

    assertTrue(result.isSuccess)
    assertEquals(listOf("r1", "r2"), backend.reviewLedger().map { it.id }, "reviews appended, order-preserving")
    assertTrue(backend.storedUpserts(SyncEntityType.REVIEW_EVENT).isEmpty(), "reviews never go through push")
  }

  @Test
  fun fsrsCardFlowsInboundOnly() = runTest {
    val backend = FakeSyncBackend()
    val store = FakeSyncStore()
    val engine = SyncEngine(backend, store)

    val card = SyncRecord(
      id = "move:m1",
      type = SyncEntityType.FSRS_CARD,
      payload = mapOf("entityId" to "m1", "stability" to 12.5),
      updatedAt = 1000L,
      clientOpId = "server:card:1",
    )
    backend.push(SyncBatch(upserts = listOf(card)))

    engine.syncOnce()
    val applied = store.appliedUpserts(SyncEntityType.FSRS_CARD)
    assertEquals(1, applied.size, "derived card applied inbound")
    assertEquals("move:m1", applied.first().id)
  }

  // ── 2.4 Cursors, rollback, cold-start backfill ───────────────────────────────

  @Test
  fun coldStartBackfillsEveryType() = runTest {
    val backend = FakeSyncBackend()
    val store = FakeSyncStore()
    val engine = SyncEngine(backend, store)

    backend.push(SyncBatch(upserts = listOf(move("m1", 1000L, "op-remote-m"))))
    backend.push(SyncBatch(upserts = listOf(combo("c1", 1500L, "op-remote-c"))))
    assertTrue(store.cursor(SyncEntityType.MOVE) == null, "cold start: no cursor")

    val result = engine.syncOnce()
    assertTrue(result.isSuccess)

    assertEquals(1, store.appliedUpserts(SyncEntityType.MOVE).size)
    assertEquals(1, store.appliedUpserts(SyncEntityType.COMBO).size)
    assertTrue(store.cursor(SyncEntityType.MOVE) != null, "cursor advanced after backfill")
  }

  @Test
  fun partialPullRollsBackToPriorCursor() = runTest {
    val backend = FakeSyncBackend()
    val store = object : FakeSyncStore() {
      // Fail when applying m2, mid-delta.
      override suspend fun apply(record: SyncRecord): Outcome<Boolean> =
        if (record.id == "m2") Outcome.failure(Failure.Storage("boom")) else super.apply(record)
    }
    val engine = SyncEngine(backend, store)

    backend.push(SyncBatch(upserts = listOf(move("m1", 1000L, "r1"), move("m2", 2000L, "r2"))))

    val result = engine.syncOnce()
    assertTrue(result.isFailure, "partial apply surfaces failure")
    // m1 applied, m2 failed, cursor NOT advanced → re-pull is safe.
    assertEquals(listOf("m1"), store.appliedUpserts(SyncEntityType.MOVE).map { it.id })
    assertNull(store.cursor(SyncEntityType.MOVE), "cursor rolled back, re-pull safe")
  }

  // ── 2.5 Honest sync status ───────────────────────────────────────────────────

  @Test
  fun pushFailureSurfacesTypedFailureWithCounts() = runTest {
    val backend = ProgrammableSyncBackend()
    val store = FakeSyncStore()
    val engine = SyncEngine(backend, store)

    store.seedPending(upserts = listOf(move("m1", 1000L, "op1"), move("m2", 2000L, "op2")))
    backend.pushFailure = Failure.Auth("session expired")

    val result = engine.syncOnce()
    assertTrue(result.isFailure)

    val status = engine.status.value
    assertEquals(SyncPhase.Idle, status.phase, "not left spinning")
    assertTrue(status.lastFailure is Failure.Auth, "typed failure, not generic")
    assertEquals(2, status.failed[SyncEntityType.MOVE], "affected count reported")
    assertEquals(2, status.queued[SyncEntityType.MOVE], "still queued for retry")
  }

  @Test
  fun networkFailureDefersConnectivity() = runTest {
    val backend = ProgrammableSyncBackend()
    val store = FakeSyncStore()
    val engine = SyncEngine(backend, store)

    store.seedPending(upserts = listOf(move("m1", 1000L, "op1")))
    backend.pushFailure = Failure.Network("offline")

    engine.syncOnce()
    assertEquals(SyncPhase.AwaitingConnectivity, engine.status.value.phase)
  }

  @Test
  fun successClearsFailureAndReportsNoUnobservedSuccess() = runTest {
    val backend = FakeSyncBackend()
    val store = FakeSyncStore()
    val engine = SyncEngine(backend, store)

    store.seedPending(upserts = listOf(move("m1", 1000L, "op1")))
    val result = engine.syncOnce()
    assertTrue(result.isSuccess)

    val status = engine.status.value
    assertEquals(SyncPhase.Idle, status.phase)
    assertNull(status.lastFailure, "no stale failure")
    assertTrue(status.failed.isEmpty(), "no failed rows after success")
    assertTrue(status.queued.isEmpty(), "drained")
  }
}
