package com.breakdex.shared.sync

import com.breakdex.shared.Outcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Proves the fake enforces the sync.v1 contract scenarios the engine depends on.
 * These run first (tasks.md: "contract fixtures drive the fake identically to
 * recorded responses") so a later engine test that passes is meaningful.
 */
class FakeSyncBackendTest {

  private fun move(id: String, updatedAt: Long, opId: String) = SyncRecord(
    id = id,
    type = SyncEntityType.MOVE,
    payload = mapOf("name" to "Windmill"),
    updatedAt = updatedAt,
    clientOpId = opId,
  )

  @Test
  fun duplicatePushIsNoOp() = runTest {
    val backend = FakeSyncBackend()
    val m = move("m1", 1000L, "op1")
    backend.push(SyncBatch(upserts = listOf(m)))
    backend.push(SyncBatch(upserts = listOf(m))) // same clientOpId

    assertEquals(listOf(m), backend.storedUpserts(SyncEntityType.MOVE), "second push must not duplicate")
    assertEquals(1, backend.allUpserts().size)
  }

  @Test
  fun lastWriterWinsOnConflict() = runTest {
    val backend = FakeSyncBackend()
    backend.push(SyncBatch(upserts = listOf(move("m1", 1000L, "op1"))))
    backend.push(SyncBatch(upserts = listOf(move("m1", 900L, "op2")))) // earlier clock

    val stored = backend.storedUpserts(SyncEntityType.MOVE)
    assertEquals(1, stored.size)
    assertEquals(1000L, stored.first().updatedAt, "earlier updateAt must lose (no hybrid)")
  }

  @Test
  fun tombstoneBeatsEarlierUpsert() = runTest {
    val backend = FakeSyncBackend()
    backend.push(SyncBatch(upserts = listOf(move("m1", 1000L, "op1"))))
    backend.push(SyncBatch(deletes = listOf(SyncTombstone("m1", SyncEntityType.MOVE, 2000L, "op2"))))

    assertTrue(backend.storedUpserts(SyncEntityType.MOVE).isEmpty(), "tombstone removes the upsert")
    assertEquals(1, backend.storedTombstones(SyncEntityType.MOVE).size)
  }

  @Test
  fun laterUpsertUndeletes() = runTest {
    val backend = FakeSyncBackend()
    backend.push(SyncBatch(upserts = listOf(move("m1", 1000L, "op1"))))
    backend.push(SyncBatch(deletes = listOf(SyncTombstone("m1", SyncEntityType.MOVE, 2000L, "op2"))))
    backend.push(SyncBatch(upserts = listOf(move("m1", 3000L, "op3")))) // later than tombstone

    assertEquals(1, backend.storedUpserts(SyncEntityType.MOVE).size, "later upsert undeletes")
    assertTrue(backend.storedTombstones(SyncEntityType.MOVE).isEmpty())
  }

  @Test
  fun pullIsCursoredAndIdempotent() = runTest {
    val backend = FakeSyncBackend()
    backend.push(SyncBatch(upserts = listOf(move("m1", 1000L, "op1"), move("m2", 2000L, "op2"))))

    val first = (backend.pull(SyncEntityType.MOVE, null) as Outcome.Success).value
    assertEquals(listOf("m1", "m2"), first.upserts.map { it.id })
    assertEquals("2000", first.cursor)

    val second = (backend.pull(SyncEntityType.MOVE, first.cursor) as Outcome.Success).value
    assertTrue(second.isEmpty, "unchanged dataset returns empty delta")
    assertEquals(first.cursor, second.cursor, "unchanged dataset repeats cursor")
  }

  @Test
  fun reviewsAreAppendOnlyAndDeduped() = runTest {
    val backend = FakeSyncBackend()
    val r1 = SyncRecord("r1", SyncEntityType.REVIEW_EVENT, mapOf("rating" to ReviewRating.GOOD.index), 1000L, "r1")
    val r2 = SyncRecord("r2", SyncEntityType.REVIEW_EVENT, mapOf("rating" to ReviewRating.AGAIN.index), 2000L, "r2")

    backend.appendReviews(listOf(r1))
    backend.appendReviews(listOf(r1, r2)) // r1 duplicated across the batch

    assertEquals(listOf(r1, r2), backend.reviewLedger(), "deduped, order-preserving")
  }
}
