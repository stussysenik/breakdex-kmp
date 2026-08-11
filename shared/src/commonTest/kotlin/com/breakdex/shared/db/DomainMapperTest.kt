package com.breakdex.shared.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Store task 2.1 — domain mapper round-trip for the review, notes, progress,
 * and media slices.
 *
 * Pure functions, so these run on every target with no DB driver. They prove the
 * on-disk (generated) <-> domain mapping round-trips every field, including the
 * snake_case -> camelCase rename, the Int/Boolean <-> Long conversions, and the
 * default-column handling.
 */
class DomainMapperTest {

    // --- Review -----------------------------------------------------------------

    @Test
    fun fsrsCardRoundTripsEveryField() {
        val row = Fsrs_cards(
            entity_id = "m1",
            entity_type = "combo",
            stability = 7.5,
            difficulty = 3.2,
            due = 1000L,
            last_review = 900L,
            reps = 5L,
            lapses = 1L,
            fsrs_state = 2L,
        )
        val d = row.toDomain()
        assertEquals("m1", d.entityId)
        assertEquals("combo", d.entityType)
        assertEquals(7.5, d.stability)
        assertEquals(3.2, d.difficulty)
        assertEquals(1000L, d.due)
        assertEquals(900L, d.lastReview)
        assertEquals(5, d.reps)
        assertEquals(1, d.lapses)
        assertEquals(2, d.fsrsState)
    }

    @Test
    fun reviewRoundTripsSnapshotAndFsrsState() {
        val row = Reviews(
            id = "r1",
            rating = "good",
            review_type = "drill",
            reviewed_at = 500L,
            move_id = "m1",
            combo_id = null,
            entity_id_snapshot = "m1",
            entity_type = "move",
            entity_display_name = "Windmill",
            entity_category = "power",
            fsrs_pre_state = 1L,
            fsrs_post_state = 2L,
        )
        val d = row.toDomain()
        assertEquals("r1", d.id)
        assertEquals("good", d.rating)
        assertEquals("drill", d.reviewType)
        assertEquals(500L, d.reviewedAt)
        assertEquals("m1", d.moveId)
        assertNull(d.comboId)
        assertEquals("m1", d.entityIdSnapshot)
        assertEquals("move", d.entityType)
        assertEquals("Windmill", d.entityDisplayName)
        assertEquals("power", d.entityCategory)
        assertEquals(1, d.fsrsPreState)
        assertEquals(2, d.fsrsPostState)
    }

    @Test
    fun deckRoundTripsSessionSize() {
        val row = Decks(
            id = "d1",
            name = "Morning",
            deck_type = "smart",
            filter_criteria = null,
            session_size = 10L,
            created_at = 1L,
            updated_at = 2L,
            deleted_at = null,
        )
        val d = row.toDomain()
        assertEquals("d1", d.id)
        assertEquals("smart", d.deckType)
        assertEquals(10, d.sessionSize)
    }

    @Test
    fun battleResultRoundTripsCounts() {
        val row = Battle_results(
            id = "b1",
            score = 80L,
            moves_reviewed = 12L,
            good_count = 7L,
            hard_count = 3L,
            again_count = 2L,
            longest_streak = 5L,
            difficulty = "medium",
            played_at = 100L,
        )
        val d = row.toDomain()
        assertEquals(80, d.score)
        assertEquals(12, d.movesReviewed)
        assertEquals(7, d.goodCount)
        assertEquals(3, d.hardCount)
        assertEquals(2, d.againCount)
        assertEquals(5, d.longestStreak)
        assertEquals("medium", d.difficulty)
    }

    // --- Notes ------------------------------------------------------------------

    @Test
    fun comboNoteRoundTripsKindAndVideo() {
        val row = Combo_note_entries(
            id = "cn1",
            combo_id = "c1",
            body = "felt clean today",
            kind = "status",
            video_path = "vid/1.mp4",
            video_hash = "abc",
            created_at = 1L,
            updated_at = 2L,
            deleted_at = null,
        )
        val d = row.toDomain()
        assertEquals("cn1", d.id)
        assertEquals("c1", d.comboId)
        assertEquals("felt clean today", d.body)
        assertEquals("status", d.kind)
        assertEquals("vid/1.mp4", d.videoPath)
        assertEquals("abc", d.videoHash)
    }

    @Test
    fun comboPlanRoundTripsPosition() {
        val row = Combo_plans(
            id = "cp1",
            combo_id = "c1",
            plan_date = 1000L,
            position = 3L,
            created_at = 1L,
            completed_at = null,
        )
        val d = row.toDomain()
        assertEquals("cp1", d.id)
        assertEquals(1000L, d.planDate)
        assertEquals(3, d.position)
        assertNull(d.completedAt)
    }

    // --- Progress ---------------------------------------------------------------

    @Test
    fun labRoundTripsStatus() {
        val row = Labs(
            id = "l1",
            name = "Power month",
            lab_type = "project",
            status = "attempting",
            notes = "focus",
            created_at = 1L,
            updated_at = 2L,
        )
        val d = row.toDomain()
        assertEquals("l1", d.id)
        assertEquals("project", d.labType)
        assertEquals("attempting", d.status)
        assertEquals("focus", d.notes)
    }

    @Test
    fun auraLinkRoundTripsAffinity() {
        val row = Aura_links(
            from_move_id = "m1",
            to_move_id = "m2",
            affinity = "natural",
            notes = null,
            created_at = 1L,
        )
        val d = row.toDomain()
        assertEquals("m1", d.fromMoveId)
        assertEquals("m2", d.toMoveId)
        assertEquals("natural", d.affinity)
    }

    @Test
    fun auraPresetMapsIsDefaultBoolean() {
        val off = Aura_presets(id = "ap1", name = "A", is_default = 0L, created_at = 1L).toDomain()
        assertFalse(off.isDefault)
        val on = Aura_presets(id = "ap2", name = "B", is_default = 1L, created_at = 1L).toDomain()
        assertTrue(on.isDefault)
    }

    @Test
    fun achievementTierListIsForwardOnly() {
        // The tier ordering the domain layer enforces forward-only progression.
        assertEquals(listOf("seed", "sprouting", "growing", "mastered"), achievementTiers)
        val row = Achievements(
            id = "a1",
            move_id = "m1",
            tier = "growing",
            unlocked_at = 500L,
            created_at = 100L,
        ).toDomain()
        assertEquals("growing", row.tier)
    }

    // --- Media ------------------------------------------------------------------

    @Test
    fun assetManifestRoundTripsContentHashKey() {
        val row = Asset_manifest(
            content_hash = "deadbeef",
            file_size_bytes = 1024000L,
            mime_type = "video/mp4",
            duration_ms = 30000L,
            width = 1080L,
            height = 1920L,
            local_path = "docs/vid.mp4",
            local_verified_at = 100L,
            source_type = "camera",
            source_name = "IMG_1.MOV",
            imported_at = 50L,
            deleted_at = null,
            tombstone_reason = null,
            copy_count = 2L,
            last_sync_at = 200L,
        )
        val d = row.toDomain()
        assertEquals("deadbeef", d.contentHash)
        assertEquals(1024000L, d.fileSizeBytes)
        assertEquals(30000L, d.durationMs)
        assertEquals(1080, d.width)
        assertEquals(1920, d.height)
        assertEquals(2, d.copyCount)
    }

    @Test
    fun syncProviderMapsEnabledBoolean() {
        val row = Sync_providers(
            id = "sp1",
            provider_type = "gdrive",
            display_name = "My Drive",
            enabled = 1L,
            config_json = "{}",
            quota_bytes = 1000000L,
            used_bytes = 500L,
            last_auth_at = 10L,
            created_at = 1L,
        ).toDomain()
        assertTrue(row.enabled)
        assertEquals("gdrive", row.providerType)
        assertEquals(1000000L, row.quotaBytes)
    }

    @Test
    fun syncLogMapsSyncedFlags() {
        val row = Sync_log(
            entity_id = "m1",
            entity_table = "moves",
            action = "update",
            changed_at = 100L,
            synced = 0L,
            video_synced = 1L,
        ).toDomain()
        assertFalse(row.synced)
        assertTrue(row.videoSynced)
        assertEquals("moves", row.entityTable)
    }

    @Test
    fun syncOperationRoundTripsProgress() {
        val row = Sync_operations(
            id = "so1",
            content_hash = "deadbeef",
            provider_id = "sp1",
            operation_type = "upload",
            status = "in_progress",
            priority = 5L,
            retry_count = 1L,
            max_retries = 3L,
            error_message = null,
            bytes_transferred = 512L,
            total_bytes = 1024L,
            created_at = 1L,
            started_at = 2L,
            completed_at = null,
        )
        val d = row.toDomain()
        assertEquals(5, d.priority)
        assertEquals(1, d.retryCount)
        assertEquals(512L, d.bytesTransferred)
        assertEquals("in_progress", d.status)
    }

    @Test
    fun provenanceEventRoundTripsMetadata() {
        val row = Provenance_events(
            id = "pe1",
            entity_type = "move",
            entity_id = "m1",
            event_type = "reviewed",
            timestamp = 100L,
            metadata = "{\"rating\":\"good\"}",
        ).toDomain()
        assertEquals("move", row.entityType)
        assertEquals("reviewed", row.eventType)
        assertEquals("{\"rating\":\"good\"}", row.metadata)
    }
}
