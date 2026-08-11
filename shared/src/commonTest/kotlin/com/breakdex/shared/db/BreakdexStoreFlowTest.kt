package com.breakdex.shared.db

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Store task 2.1b — the reactive half of the domain layer.
 *
 * Proves the read surfaces are *live*: a Flow opened against the store emits the
 * post-write state without polling. These run on every platform that supplies an
 * [inMemoryDatabase] (see `TestDriver.kt`).
 *
 * The write surface exercised here is only [BreakdexStore.upsertMove] (the one
 * write the store currently exposes); the combo/read tests prove the query
 * wiring (steps re-read per emit, soft-delete filtering) over that same path.
 */
class BreakdexStoreFlowTest {

    @Test
    fun watchMovesEmitsOnWrite() = runTest {
        val store = inMemoryStore()
        val now = 1_000L

        // The library Flow starts empty.
        assertTrue(store.watchMoves().first().isEmpty(), "starts empty")

        // A write makes the Flow emit the new row.
        store.upsertMove(move("m1", "windmill", now), changedAt = now)

        val afterInsert = store.watchMoves().first()
        assertEquals(1, afterInsert.size)
        assertEquals("windmill", afterInsert.first().name)

        // A second transaction renames it; the Flow must emit the new name.
        store.upsertMove(move("m1", "flare", now + 1), changedAt = now + 1)

        val afterRename = store.watchMoves().first()
        assertEquals(1, afterRename.size)
        assertEquals("flare", afterRename.first().name)
    }

    @Test
    fun watchMoveEmitsThenNullOnSoftDelete() = runTest {
        val store = inMemoryStore()
        val now = 2_000L
        store.upsertMove(move("m1", "windmill", now), changedAt = now)

        assertEquals("windmill", store.watchMove("m1").first()?.name)

        // Soft-delete: set deleted_at. The single-move Flow must emit null,
        // because the read query filters `deleted_at IS NULL`.
        store.upsertMove(move("m1", "windmill", now).copy(deletedAt = now + 1), changedAt = now + 1)

        assertNull(store.watchMove("m1").first(), "deleted move is filtered out")
    }

    @Test
    fun watchMovesOrdersNewestFirst() = runTest {
        val store = inMemoryStore()
        val now = 3_000L
        store.upsertMove(move("m1", "windmill", now), changedAt = now)
        store.upsertMove(move("m2", "flare", now + 1), changedAt = now + 1)

        val names = store.watchMoves().first().map { it.name }
        assertEquals(listOf("flare", "windmill"), names, "ordered by created_at DESC")
    }

    // --- fixtures ------------------------------------------------------------

    private fun move(id: String, name: String, now: Long) = Move(
        id = id,
        name = name,
        createdAt = now,
    )
}
