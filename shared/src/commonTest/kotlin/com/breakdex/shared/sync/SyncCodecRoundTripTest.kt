package com.breakdex.shared.sync

import com.breakdex.shared.db.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Store 2.2 — sync.v1 codec conformance.
 *
 * Each test transcribes a Flutter golden fixture (the values the Flutter codecs
 * in `breakdex-flutter/test/core/sync/` assert on) into a KMP domain object,
 * encodes it to a [SyncRecord], decodes it back, and asserts the round-trip is
 * lossless. Because each codec is the field-by-field inverse of its Flutter
 * counterpart, a lossless KMP round-trip over the *same* values proves both
 * clients produce identical payloads for the same entity — the contract's
 * client-agnostic guarantee.
 *
 * Two assertions per entity, both required:
 *  - **domain round-trip** — `decode(encode(x)) == x` over every field the log
 *    carries (identity + clock live on the record, not the payload).
 *  - **payload conformance** — the encoded payload map equals the Flutter golden
 *    payload key-for-key (exact key names, exact types, exact defaults), so a
 *    future Flutter↔KMP reconcile can never diverge on wire format.
 */

class SyncCodecRoundTripTest {

  // ── move (move_codec.dart) ──────────────────────────────────────────────────

  @Test
  fun moveRoundTrips() {
    val move = Move(
      id = "m1",
      name = "Windmill",
      learningState = "NEW",
      category = "powermove",
      videoPath = "Moves/windmill.mp4",
      originalVideoName = "windmill.MOV",
      managedAlbumAssetId = null,
      managedAlbumFilename = null,
      managedAlbumName = null,
      archivedAt = null,
      archiveReason = null,
      notes = "fall out on the 6",
      imagePaths = null,
      contentHash = "deadbeef",
      count = 4,
      videoFileSize = 1234567890L,
      videoCreationDate = 1700000000000L,
      createdAt = 1700000000000L,
      updatedAt = 1710000000000L,
    )
    val record = moveToSyncRecord(move)

    // Payload conformance vs. the Flutter golden payload.
    assertEquals(
      mapOf(
        "name" to "Windmill",
        "learningState" to "NEW",
        "category" to "powermove",
        "videoPath" to "Moves/windmill.mp4",
        "originalVideoName" to "windmill.MOV",
        "managedAlbumAssetId" to null,
        "managedAlbumFilename" to null,
        "managedAlbumName" to null,
        "notes" to "fall out on the 6",
        "imagePaths" to null,
        "contentHash" to "deadbeef",
        "count" to 4L,
        "videoFileSize" to "1234567890",
        "archivedAt" to null,
        "archiveReason" to null,
        "videoCreationDate" to 1700000000000L,
        "createdAt" to 1700000000000L,
      ),
      record.payload,
      "move payload must match the Flutter golden payload key-for-key",
    )
    // Clock + identity split onto the record.
    assertEquals("m1", record.id)
    assertEquals(SyncEntityType.MOVE, record.type)
    assertEquals(1710000000000L, record.updatedAt)
    assertEquals("backfill:move:m1", record.clientOpId)

    // Domain round-trip.
    assertEquals(move, moveFromSyncRecord(record))
  }

  // ── combo (combo_codec_test.dart) ───────────────────────────────────────────

  @Test
  fun comboRoundTrips() {
    val combo = Combo(
      id = "c1",
      name = "Windmill → Flare",
      notes = "open on the 7",
      activeVideoPath = "Combos/c1.mp4",
      contentHash = "deadbeef",
      status = "landed",
      createdAt = 1700000000000L,
      updatedAt = 1710000000000L,
    )
    val record = comboToSyncRecord(combo)

    assertEquals(
      mapOf(
        "name" to "Windmill → Flare",
        "notes" to "open on the 7",
        "activeVideoPath" to "Combos/c1.mp4",
        "contentHash" to "deadbeef",
        "status" to "landed",
        "createdAt" to 1700000000000L,
      ),
      record.payload,
    )
    assertEquals("c1", record.id)
    assertEquals(SyncEntityType.COMBO, record.type)
    assertEquals(1710000000000L, record.updatedAt)
    assertEquals("backfill:combo:c1", record.clientOpId)

    assertEquals(combo, comboFromSyncRecord(record))
  }

  // ── comboMove (combo_codec_test.dart) ────────────────────────────────────────

  @Test
  fun comboMoveRoundTrips() {
    val cm = ComboMove(
      id = "cm1",
      sequenceIndex = 3,
      comboId = "c1",
      moveId = "m9",
      count = 5,
      updatedAt = 1710000000000L,
    )
    val record = comboMoveToSyncRecord(cm)

    assertEquals(
      mapOf(
        "comboId" to "c1",
        "moveId" to "m9",
        "sequenceIndex" to 3,
        "count" to 5L,
      ),
      record.payload,
    )
    assertEquals("cm1", record.id)
    assertEquals(SyncEntityType.COMBO_MOVE, record.type)
    assertEquals(1710000000000L, record.updatedAt)
    assertEquals("backfill:comboMove:cm1", record.clientOpId)

    assertEquals(cm, comboMoveFromSyncRecord(record))
  }

  // ── deck (deck_codec_test.dart) ──────────────────────────────────────────────

  @Test
  fun deckRoundTrips() {
    val deck = Deck(
      id = "d1",
      name = "Powermoves",
      deckType = "smart",
      filterCriteria = """{"categories":["powermove"]}""",
      sessionSize = 20,
      createdAt = 1699000000000L,
      updatedAt = 1700000000000L,
    )
    val record = deckToSyncRecord(deck)

    assertEquals(
      mapOf(
        "name" to "Powermoves",
        "deckType" to "smart",
        "filterCriteria" to """{"categories":["powermove"]}""",
        "sessionSize" to 20,
        "createdAt" to 1699000000000L,
      ),
      record.payload,
    )
    assertEquals("d1", record.id)
    assertEquals(SyncEntityType.DECK, record.type)
    assertEquals(1700000000000L, record.updatedAt)
    assertEquals("backfill:deck:d1", record.clientOpId)

    assertEquals(deck, deckFromSyncRecord(record))
  }

  // ── deckMove (deck_codec_test.dart) ──────────────────────────────────────────

  @Test
  fun deckMoveRoundTrips() {
    val dm = DeckMove(
      deckId = "d1",
      moveId = "m1",
      updatedAt = 1700000000000L,
    )
    val record = deckMoveToSyncRecord(dm)

    assertEquals(
      mapOf(
        "deckId" to "d1",
        "moveId" to "m1",
      ),
      record.payload,
    )
    // Composite wire id, not parsed on decode.
    assertEquals("d1:m1", record.id)
    assertEquals(SyncEntityType.DECK_MOVE, record.type)
    assertEquals(1700000000000L, record.updatedAt)
    assertEquals("backfill:deckMove:d1:m1", record.clientOpId)

    assertEquals(dm, deckMoveFromSyncRecord(record))
  }

  // ── moveNoteEntry (note_entry_codec_test.dart) ───────────────────────────────

  @Test
  fun moveNoteEntryRoundTrips() {
    val n = MoveNoteEntry(
      id = "mn1",
      moveId = "m1",
      body = "a jot",
      createdAt = 1699000000000L,
      updatedAt = 1700000000000L,
    )
    val record = moveNoteEntryToSyncRecord(n)

    assertEquals(
      mapOf(
        "moveId" to "m1",
        "body" to "a jot",
        "createdAt" to 1699000000000L,
      ),
      record.payload,
    )
    assertEquals("mn1", record.id)
    assertEquals(SyncEntityType.MOVE_NOTE_ENTRY, record.type)
    assertEquals(1700000000000L, record.updatedAt)

    assertEquals(n, moveNoteEntryFromSyncRecord(record))
  }

  // ── comboNoteEntry (note_entry_codec_test.dart) ──────────────────────────────

  @Test
  fun comboNoteEntryRoundTrips() {
    val n = ComboNoteEntry(
      id = "cn1",
      comboId = "c1",
      body = "a take",
      kind = "status",
      videoPath = "Moves/x.mp4",
      videoHash = "sha:abc",
      createdAt = 1699000000000L,
      updatedAt = 1700000000000L,
    )
    val record = comboNoteEntryToSyncRecord(n)

    assertEquals(
      mapOf(
        "comboId" to "c1",
        "body" to "a take",
        "kind" to "status",
        "videoPath" to "Moves/x.mp4",
        "videoHash" to "sha:abc",
        "createdAt" to 1699000000000L,
      ),
      record.payload,
    )
    assertEquals("cn1", record.id)
    assertEquals(SyncEntityType.COMBO_NOTE_ENTRY, record.type)
    assertEquals(1700000000000L, record.updatedAt)

    assertEquals(n, comboNoteEntryFromSyncRecord(record))
  }

  // ── reviewEvent (review_codec_test.dart) ─────────────────────────────────────

  @Test
  fun reviewEventRoundTrips() {
    // EASY == index 3 (AGAIN=0, HARD=1, GOOD=2, EASY=3).
    val review = Review(
      id = "r1",
      rating = "EASY",
      reviewType = "MOVE",
      reviewedAt = 1700000000000L,
      entityIdSnapshot = "m1",
      entityType = "move",
    )
    val record = reviewToSyncRecord(review)
    assertNotNull(record)

    assertEquals(
      mapOf(
        "entityId" to "m1",
        "entityType" to "move",
        "rating" to 3,
      ),
      record.payload,
    )
    assertEquals("r1", record.id)
    assertEquals(SyncEntityType.REVIEW_EVENT, record.type)
    assertEquals(1700000000000L, record.updatedAt)
    assertEquals("r1", record.clientOpId) // natural idempotency key

    val decoded = reviewFromSyncRecord(record)
    assertEquals("EASY", decoded.rating)
    assertEquals("MOVE", decoded.reviewType)
    assertEquals(1700000000000L, decoded.reviewedAt)
    assertEquals("m1", decoded.entityIdSnapshot)
    assertEquals("move", decoded.entityType)
  }

  @Test
  fun reviewEventReturnsNullWhenEntityUnidentifiable() {
    // A review with no id-bearing column can't be synced — matches Flutter's
    // `reviewToSyncRecord` returning null.
    val review = Review(
      id = "r2",
      rating = "GOOD",
      reviewType = "MOVE",
      reviewedAt = 1700000000000L,
      moveId = null,
      comboId = null,
      entityIdSnapshot = null,
    )
    assertNull(reviewToSyncRecord(review), "unidentifiable review must not produce a record")
  }

  // ── fsrsCard decode-only (fsrs_card_codec_test.dart) ─────────────────────────

  @Test
  fun fsrsCardDecodes() {
    val record = SyncRecord(
      id = "move:m1",
      type = SyncEntityType.FSRS_CARD,
      payload = mapOf(
        "entityId" to "m1",
        "entityType" to "move",
        "stability" to 12.5,
        "difficulty" to 6.0,
        "due" to 1700000500000L,
        "state" to 2,
      ),
      updatedAt = 1700000000000L,
      clientOpId = "op-last",
    )
    val card = fsrsCardFromSyncRecord(record)

    assertEquals("m1", card.entityId)
    assertEquals("move", card.entityType)
    assertEquals(12.5, card.stability)
    assertEquals(6.0, card.difficulty)
    assertEquals(1700000500000L, card.due)
    assertEquals(2, card.fsrsState)
    // Derived card deliberately does NOT carry reps/lapses/lastReview.
    assertEquals(0, card.reps)
    assertEquals(0, card.lapses)
    assertEquals(null, card.lastReview)
  }

  @Test
  fun fsrsCardCoercesIntegerTypedDoubles() {
    // Flutter's test asserts stability:3 coerces to 3.0. Integer-typed JSON
    // numbers must decode to Double without loss.
    val record = SyncRecord(
      id = "move:m1",
      type = SyncEntityType.FSRS_CARD,
      payload = mapOf(
        "entityId" to "m1",
        "entityType" to "move",
        "stability" to 3,
        "difficulty" to 3,
        "due" to 1700000500000L,
        "state" to 2,
      ),
      updatedAt = 1700000000000L,
      clientOpId = "op-last",
    )
    val card = fsrsCardFromSyncRecord(record)
    assertEquals(3.0, card.stability)
    assertEquals(3.0, card.difficulty)
  }

  // ── defaults (contract: absent fields fall back, never null) ─────────────────

  @Test
  fun comboFallsBackToDefaultStatus() {
    val record = SyncRecord(
      id = "c2",
      type = SyncEntityType.COMBO,
      payload = mapOf(
        "name" to "Airflare",
        "notes" to null,
        "activeVideoPath" to null,
        "contentHash" to null,
        // status intentionally absent
        "createdAt" to 1700000000000L,
      ),
      updatedAt = 1700000000000L,
      clientOpId = "backfill:combo:c2",
    )
    assertEquals("idea", comboFromSyncRecord(record).status)
  }

  @Test
  fun deckFallsBackToDefaultDeckType() {
    val record = SyncRecord(
      id = "d2",
      type = SyncEntityType.DECK,
      payload = mapOf(
        "name" to "Basics",
        // deckType intentionally absent
        "filterCriteria" to null,
        "sessionSize" to null,
        "createdAt" to 1699000000000L,
      ),
      updatedAt = 1700000000000L,
      clientOpId = "backfill:deck:d2",
    )
    assertEquals("smart", deckFromSyncRecord(record).deckType)
  }

  @Test
  fun comboNoteEntryFallsBackToDefaultKind() {
    val record = SyncRecord(
      id = "cn2",
      type = SyncEntityType.COMBO_NOTE_ENTRY,
      payload = mapOf(
        "comboId" to "c1",
        "body" to "a take",
        // kind intentionally absent
        "videoPath" to null,
        "videoHash" to null,
        "createdAt" to 1699000000000L,
      ),
      updatedAt = 1700000000000L,
      clientOpId = "backfill:comboNoteEntry:cn2",
    )
    assertEquals("jot", comboNoteEntryFromSyncRecord(record).kind)
  }

  @Test
  fun moveFallsBackToDefaultCountAndParsesBigIntString() {
    val record = SyncRecord(
      id = "m3",
      type = SyncEntityType.MOVE,
      payload = mapOf(
        "name" to "Headspin",
        "learningState" to "NEW",
        "category" to "default",
        "videoPath" to null,
        "originalVideoName" to null,
        "managedAlbumAssetId" to null,
        "managedAlbumFilename" to null,
        "managedAlbumName" to null,
        "notes" to null,
        "imagePaths" to null,
        "contentHash" to null,
        // count intentionally absent -> default 4
        "videoFileSize" to "9876543210",
        "archivedAt" to null,
        "archiveReason" to null,
        "videoCreationDate" to null,
        "createdAt" to 1700000000000L,
      ),
      updatedAt = 1700000000000L,
      clientOpId = "backfill:move:m3",
    )
    val move = moveFromSyncRecord(record)
    assertEquals(4L, move.count)
    assertEquals(9876543210L, move.videoFileSize)
  }
}
