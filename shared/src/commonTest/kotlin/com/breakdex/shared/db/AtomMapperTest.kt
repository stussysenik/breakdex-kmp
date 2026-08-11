package com.breakdex.shared.db

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Store task 4 — atom round-trip.
 *
 * Validates the on-disk <-> domain mapping layer. These are pure functions, so
 * the test runs on every target with no DB driver. The spec's "combo preserves
 * order and counts" scenario is exercised at the mapping level here; the
 * query-level round-trip (ORDER BY sequence_index actually returning rows in
 * order) is covered by the DB integration test in verify_store.sh (task 3.1).
 */
class AtomMapperTest {

    @Test
    fun moveRoundTripsEveryField() {
        val row = Moves(
            id = "m1",
            name = "Windmill",
            learning_state = "LEARNING",
            category = "power",
            video_path = "/vid/1.mp4",
            original_video_name = "IMG_1.MOV",
            managed_album_asset_id = "ast-1",
            managed_album_filename = "f1",
            managed_album_name = "Album",
            archived_at = 1000L,
            archive_reason = "done",
            notes = "keep spinning",
            image_paths = "/img/1.jpg",
            content_hash = "abc",
            count = 8,
            video_file_size = 1024000L,
            video_creation_date = 500L,
            created_at = 1L,
            updated_at = 2L,
            deleted_at = null,
        )
        val domain = row.toDomain()
        assertEquals("m1", domain.id)
        assertEquals("Windmill", domain.name)
        assertEquals("LEARNING", domain.learningState)
        assertEquals("power", domain.category)
        assertEquals("/vid/1.mp4", domain.videoPath)
        assertEquals("IMG_1.MOV", domain.originalVideoName)
        assertEquals("ast-1", domain.managedAlbumAssetId)
        assertEquals("f1", domain.managedAlbumFilename)
        assertEquals("Album", domain.managedAlbumName)
        assertEquals(1000L, domain.archivedAt)
        assertEquals("done", domain.archiveReason)
        assertEquals("keep spinning", domain.notes)
        assertEquals("/img/1.jpg", domain.imagePaths)
        assertEquals("abc", domain.contentHash)
        assertEquals(8L, domain.count)
        assertEquals(1024000L, domain.videoFileSize)
        assertEquals(500L, domain.videoCreationDate)
        assertEquals(1L, domain.createdAt)
        assertEquals(2L, domain.updatedAt)
        assertEquals(null, domain.deletedAt)
    }

    @Test
    fun comboPreservesOrderAndCountsThroughSteps() {
        // Spec scenario: steps [A(count 2), B(count 4), A(count 2)] — duplicate
        // membership and per-step counts must read back identically.
        val steps = listOf(
            ComboMove(id = "cm1", sequenceIndex = 0, comboId = "c1", moveId = "A", count = 2),
            ComboMove(id = "cm2", sequenceIndex = 1, comboId = "c1", moveId = "B", count = 4),
            ComboMove(id = "cm3", sequenceIndex = 2, comboId = "c1", moveId = "A", count = 2),
        )
        val combo = Combos(
            id = "c1",
            name = "Entry to Windmill",
            notes = null,
            active_video_path = null,
            content_hash = null,
            status = "attempting",
            created_at = 10L,
            updated_at = 20L,
            deleted_at = null,
        ).toDomain(steps = steps.map { it })

        assertEquals("c1", combo.id)
        assertEquals("attempting", combo.status)
        assertEquals(3, combo.steps.size)
        // Order preserved.
        assertEquals(listOf("cm1", "cm2", "cm3"), combo.steps.map { it.id })
        // Duplicate membership preserved (A appears twice).
        assertEquals(listOf("A", "B", "A"), combo.steps.map { it.moveId })
        // Per-step counts preserved.
        assertEquals(listOf(2L, 4L, 2L), combo.steps.map { it.count })
        // Sequence indices preserved.
        assertEquals(listOf(0, 1, 2), combo.steps.map { it.sequenceIndex })
    }

    @Test
    fun comboMoveMapsSequenceAndCount() {
        val row = Combo_moves(
            id = "cm1",
            sequence_index = 2L,
            combo_id = "c1",
            move_id = "A",
            count = 7L,
            updated_at = 5L,
            deleted_at = null,
        ).toDomain()
        assertEquals(2, row.sequenceIndex)
        assertEquals("c1", row.comboId)
        assertEquals("A", row.moveId)
        assertEquals(7L, row.count)
    }

    @Test
    fun setOfSetsMapsItems() {
        val items = listOf(
            SetItem(id = "si1", setId = "s1", itemType = "move", itemId = "m1", position = 0),
            SetItem(id = "si2", setId = "s1", itemType = "combo", itemId = "c1", position = 1),
            SetItem(id = "si3", setId = "s1", itemType = "set", itemId = "s0", position = 2),
        )
        val set = Sets(
            id = "s1",
            name = "Practice",
            description = "today",
            learning_state = 1L,
            created_at = 1L,
            updated_at = 2L,
        ).toDomain(items = items.map { it })

        assertEquals("s1", set.id)
        assertEquals("Practice", set.name)
        assertEquals("today", set.description)
        assertEquals(1, set.learningState)
        assertEquals(3, set.items.size)
        assertEquals(listOf("move", "combo", "set"), set.items.map { it.itemType })
        assertEquals(listOf("m1", "c1", "s0"), set.items.map { it.itemId })
        assertEquals(listOf(0, 1, 2), set.items.map { it.position })
    }

    @Test
    fun setItemMapsTypeAndPosition() {
        val row = Set_items(
            id = "si1",
            set_id = "s1",
            item_type = "combo",
            item_id = "c1",
            position = 3L,
        ).toDomain()
        assertEquals("si1", row.id)
        assertEquals("s1", row.setId)
        assertEquals("combo", row.itemType)
        assertEquals("c1", row.itemId)
        assertEquals(3, row.position)
    }
}
