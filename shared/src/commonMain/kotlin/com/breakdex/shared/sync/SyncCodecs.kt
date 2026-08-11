package com.breakdex.shared.sync

import com.breakdex.shared.db.*

/**
 * sync.v1 payload codecs: domain entity ⇄ provider-neutral payload (store 2.2).
 *
 * Each encode/decode pair is the exact inverse of the Flutter codec named in its
 * doc comment (`breakdex-flutter/lib/core/sync/codecs/`). The payload map shape,
 * key names, timestamp convention (epoch-millis Long), and the clock/identity
 * split are all transcribed field-by-field so both clients emit byte-identical
 * payloads for the same entity — the contract's client-agnostic guarantee.
 *
 * Pure functions, no I/O: a codec is a pure (domain -> map) / (map -> domain)
 * transform, so the round-trip gate can prove losslessness without a DB or
 * network. The [SyncRecord] wrappers attach the split-out identity + LWW clock +
 * idempotency key exactly as the Flutter `…ToSyncRecord` wrappers do.
 *
 * All timestamps are epoch-millis (Long). See store NOTES.md N1.
 */

/** Review-rating enum — declaration order IS the wire index (0=AGAIN … 3=EASY). */
enum class ReviewRating(val dbValue: String, val index: Int) {
  AGAIN("AGAIN", 0),
  HARD("HARD", 1),
  GOOD("GOOD", 2),
  EASY("EASY", 3);

  companion object {
    fun fromDbValue(value: String): ReviewRating =
      entries.firstOrNull { it.dbValue == value } ?: AGAIN

    fun fromIndex(index: Int): ReviewRating =
      entries.firstOrNull { it.index == index } ?: AGAIN
  }
}

// ── move ⇄ payload (move_codec.dart) ──────────────────────────────────────────

/** Project a [Move] onto its [SyncRecord] (inverse: [moveFromSyncRecord]). */
fun moveToSyncRecord(m: Move): SyncRecord = SyncRecord(
  id = m.id,
  type = SyncEntityType.MOVE,
  payload = moveToPayload(m),
  updatedAt = m.updatedAt ?: m.createdAt,
  clientOpId = "backfill:move:${m.id}",
)

/** The JSON-safe descriptive payload for a move (see [moveToSyncRecord]). */
fun moveToPayload(m: Move): Map<String, Any?> = mapOf(
  "name" to m.name,
  "learningState" to m.learningState,
  "category" to m.category,
  "videoPath" to m.videoPath,
  "originalVideoName" to m.originalVideoName,
  "managedAlbumAssetId" to m.managedAlbumAssetId,
  "managedAlbumFilename" to m.managedAlbumFilename,
  "managedAlbumName" to m.managedAlbumName,
  "notes" to m.notes,
  "imagePaths" to m.imagePaths,
  "contentHash" to m.contentHash,
  "count" to m.count,
  // BigInt in Flutter: carried as a lossless decimal string, never a JS number.
  "videoFileSize" to m.videoFileSize?.toString(),
  "archivedAt" to m.archivedAt,
  "archiveReason" to m.archiveReason,
  "videoCreationDate" to m.videoCreationDate,
  "createdAt" to m.createdAt,
)

/** Decode a pulled move [record] back into a [Move] (inverse of [moveToPayload]). */
fun moveFromSyncRecord(record: SyncRecord): Move {
  val p = record.payload
  return Move(
    id = record.id,
    name = p["name"] as String,
    learningState = p["learningState"] as String,
    category = p["category"] as String,
    videoPath = p["videoPath"] as? String,
    originalVideoName = p["originalVideoName"] as? String,
    managedAlbumAssetId = p["managedAlbumAssetId"] as? String,
    managedAlbumFilename = p["managedAlbumFilename"] as? String,
    managedAlbumName = p["managedAlbumName"] as? String,
    notes = p["notes"] as? String,
    imagePaths = p["imagePaths"] as? String,
    contentHash = p["contentHash"] as? String,
    count = (p["count"] as? Number)?.toLong() ?: 4L,
    videoFileSize = (p["videoFileSize"] as? String)?.toLongOrNull(),
    archivedAt = (p["archivedAt"] as? Number)?.toLong(),
    archiveReason = p["archiveReason"] as? String,
    videoCreationDate = (p["videoCreationDate"] as? Number)?.toLong(),
    createdAt = (p["createdAt"] as Number).toLong(),
    updatedAt = record.updatedAt,
  )
}

// ── combo / comboMove ⇄ payload (combo_codec.dart) ────────────────────────────

/** Project a [Combo] onto its [SyncRecord] (inverse: [comboFromSyncRecord]). */
fun comboToSyncRecord(c: Combo): SyncRecord = SyncRecord(
  id = c.id,
  type = SyncEntityType.COMBO,
  payload = comboToPayload(c),
  updatedAt = c.updatedAt ?: c.createdAt,
  clientOpId = "backfill:combo:${c.id}",
)

/** The JSON-safe descriptive payload for a combo (see [comboToSyncRecord]). */
fun comboToPayload(c: Combo): Map<String, Any?> = mapOf(
  "name" to c.name,
  "notes" to c.notes,
  "activeVideoPath" to c.activeVideoPath,
  "contentHash" to c.contentHash,
  "status" to c.status,
  "createdAt" to c.createdAt,
)

/** Decode a pulled combo [record] back into a [Combo] (inverse of [comboToPayload]). */
fun comboFromSyncRecord(record: SyncRecord): Combo {
  val p = record.payload
  return Combo(
    id = record.id,
    name = p["name"] as String,
    notes = p["notes"] as? String,
    activeVideoPath = p["activeVideoPath"] as? String,
    contentHash = p["contentHash"] as? String,
    status = (p["status"] as? String) ?: "idea",
    createdAt = (p["createdAt"] as Number).toLong(),
    updatedAt = record.updatedAt,
  )
}

/** Project a [ComboMove] onto its [SyncRecord] (inverse: [comboMoveFromSyncRecord]). */
fun comboMoveToSyncRecord(cm: ComboMove): SyncRecord = SyncRecord(
  id = cm.id,
  type = SyncEntityType.COMBO_MOVE,
  payload = comboMoveToPayload(cm),
  updatedAt = cm.updatedAt ?: 0L, // epoch-0 guard: oldest-possible, never wins.
  clientOpId = "backfill:comboMove:${cm.id}",
)

/** The JSON-safe payload for a combo step (see [comboMoveToSyncRecord]). */
fun comboMoveToPayload(cm: ComboMove): Map<String, Any?> = mapOf(
  "comboId" to cm.comboId,
  "moveId" to cm.moveId,
  "sequenceIndex" to cm.sequenceIndex,
  "count" to cm.count,
)

/** Decode a pulled combo-step [record] into a [ComboMove] (inverse of [comboMoveToPayload]). */
fun comboMoveFromSyncRecord(record: SyncRecord): ComboMove {
  val p = record.payload
  return ComboMove(
    id = record.id,
    comboId = p["comboId"] as String,
    moveId = p["moveId"] as String,
    sequenceIndex = (p["sequenceIndex"] as Number).toInt(),
    count = (p["count"] as? Number)?.toLong() ?: 1L,
    updatedAt = record.updatedAt,
  )
}

// ── deck / deckMove ⇄ payload (deck_codec.dart) ───────────────────────────────

/** Composite wire id for a deck-move join row (the table has no synthetic id). */
fun deckMoveWireId(deckId: String, moveId: String): String = "$deckId:$moveId"

/** Project a [Deck] onto its [SyncRecord] (inverse: [deckFromSyncRecord]). */
fun deckToSyncRecord(d: Deck): SyncRecord = SyncRecord(
  id = d.id,
  type = SyncEntityType.DECK,
  payload = deckToPayload(d),
  updatedAt = d.updatedAt,
  clientOpId = "backfill:deck:${d.id}",
)

/** The JSON-safe descriptive payload for a deck (see [deckToSyncRecord]). */
fun deckToPayload(d: Deck): Map<String, Any?> = mapOf(
  "name" to d.name,
  "deckType" to d.deckType,
  "filterCriteria" to d.filterCriteria,
  "sessionSize" to d.sessionSize,
  "createdAt" to d.createdAt,
)

/** Decode a pulled deck [record] into a [Deck] (inverse of [deckToPayload]). */
fun deckFromSyncRecord(record: SyncRecord): Deck {
  val p = record.payload
  return Deck(
    id = record.id,
    name = p["name"] as String,
    deckType = (p["deckType"] as? String) ?: "smart",
    filterCriteria = p["filterCriteria"] as? String,
    sessionSize = (p["sessionSize"] as? Number)?.toInt(),
    createdAt = (p["createdAt"] as Number).toLong(),
    updatedAt = record.updatedAt,
  )
}

/** Project a [DeckMove] onto its [SyncRecord] (inverse: [deckMoveFromSyncRecord]). */
fun deckMoveToSyncRecord(dm: DeckMove): SyncRecord = SyncRecord(
  id = deckMoveWireId(dm.deckId, dm.moveId),
  type = SyncEntityType.DECK_MOVE,
  payload = deckMoveToPayload(dm),
  updatedAt = dm.updatedAt ?: 0L, // epoch-0 guard: oldest-possible, never wins.
  clientOpId = "backfill:deckMove:${dm.deckId}:${dm.moveId}",
)

/** The JSON-safe payload for a deck-move join (see [deckMoveToSyncRecord]). */
fun deckMoveToPayload(dm: DeckMove): Map<String, Any?> = mapOf(
  "deckId" to dm.deckId,
  "moveId" to dm.moveId,
)

/**
 * Decode a pulled deck-move [record] into a [DeckMove] (inverse of
 * [deckMoveToPayload]). Identity comes from `payload` (deckId + moveId), never by
 * parsing the composite [SyncRecord.id].
 */
fun deckMoveFromSyncRecord(record: SyncRecord): DeckMove {
  val p = record.payload
  return DeckMove(
    deckId = p["deckId"] as String,
    moveId = p["moveId"] as String,
    updatedAt = record.updatedAt,
  )
}

// ── moveNoteEntry / comboNoteEntry ⇄ payload (note_entry_codec.dart) ──────────

/** Project a [MoveNoteEntry] onto its [SyncRecord] (inverse: [moveNoteEntryFromSyncRecord]). */
fun moveNoteEntryToSyncRecord(n: MoveNoteEntry): SyncRecord = SyncRecord(
  id = n.id,
  type = SyncEntityType.MOVE_NOTE_ENTRY,
  payload = moveNoteEntryToPayload(n),
  updatedAt = n.updatedAt ?: n.createdAt,
  clientOpId = "backfill:moveNoteEntry:${n.id}",
)

/** The JSON-safe descriptive payload for a move note entry. */
fun moveNoteEntryToPayload(n: MoveNoteEntry): Map<String, Any?> = mapOf(
  "moveId" to n.moveId,
  "body" to n.body,
  "createdAt" to n.createdAt,
)

/** Decode a pulled move note [record] into a [MoveNoteEntry] (inverse of [moveNoteEntryToPayload]). */
fun moveNoteEntryFromSyncRecord(record: SyncRecord): MoveNoteEntry {
  val p = record.payload
  return MoveNoteEntry(
    id = record.id,
    moveId = p["moveId"] as String,
    body = p["body"] as String,
    createdAt = (p["createdAt"] as Number).toLong(),
    updatedAt = record.updatedAt,
  )
}

/** Project a [ComboNoteEntry] onto its [SyncRecord] (inverse: [comboNoteEntryFromSyncRecord]). */
fun comboNoteEntryToSyncRecord(n: ComboNoteEntry): SyncRecord = SyncRecord(
  id = n.id,
  type = SyncEntityType.COMBO_NOTE_ENTRY,
  payload = comboNoteEntryToPayload(n),
  updatedAt = n.updatedAt ?: n.createdAt,
  clientOpId = "backfill:comboNoteEntry:${n.id}",
)

/** The JSON-safe descriptive payload for a combo note entry. */
fun comboNoteEntryToPayload(n: ComboNoteEntry): Map<String, Any?> = mapOf(
  "comboId" to n.comboId,
  "body" to n.body,
  "kind" to n.kind,
  "videoPath" to n.videoPath,
  "videoHash" to n.videoHash,
  "createdAt" to n.createdAt,
)

/** Decode a pulled combo note [record] into a [ComboNoteEntry] (inverse of [comboNoteEntryToPayload]). */
fun comboNoteEntryFromSyncRecord(record: SyncRecord): ComboNoteEntry {
  val p = record.payload
  return ComboNoteEntry(
    id = record.id,
    comboId = p["comboId"] as String,
    body = p["body"] as String,
    kind = (p["kind"] as? String) ?: "jot",
    videoPath = p["videoPath"] as? String,
    videoHash = p["videoHash"] as? String,
    createdAt = (p["createdAt"] as Number).toLong(),
    updatedAt = record.updatedAt,
  )
}

// ── reviewEvent ⇄ payload (review_codec.dart) ─────────────────────────────────

/**
 * Project a [Review] onto its append-only [SyncRecord], or `null` when the
 * reviewed entity cannot be identified (a pre-snapshot review whose entity was
 * since deleted). `clientOpId` is the review's own id — the natural idempotency
 * key. Inverse: [reviewFromSyncRecord].
 */
fun reviewToSyncRecord(r: Review): SyncRecord? {
  val entityId = r.entityIdSnapshot ?: r.moveId ?: r.comboId
  if (entityId == null) return null
  val entityType = r.entityType ?: (if (r.moveId != null) "move" else "combo")
  return SyncRecord(
    id = r.id,
    type = SyncEntityType.REVIEW_EVENT,
    payload = mapOf(
      "entityId" to entityId,
      "entityType" to entityType,
      // The backend keys FSRS on the rating's DB index, not its string label.
      "rating" to ReviewRating.fromDbValue(r.rating).index,
    ),
    updatedAt = r.reviewedAt,
    clientOpId = r.id,
  )
}

/**
 * Decode a pulled `reviewEvent` [record] into a [Review] (inverse of
 * [reviewToSyncRecord] over the fields the event carries). FK columns are left
 * null (the pulled entity may not have arrived yet); `reviewType` is derived from
 * `entityType`. Denormalized locals the log never carried stay null.
 */
fun reviewFromSyncRecord(record: SyncRecord): Review {
  val p = record.payload
  val entityType = p["entityType"] as String
  return Review(
    id = record.id,
    rating = ReviewRating.fromIndex((p["rating"] as Number).toInt()).dbValue,
    reviewType = if (entityType == "combo") "COMBO" else "MOVE",
    reviewedAt = record.updatedAt,
    entityIdSnapshot = p["entityId"] as String,
    entityType = entityType,
  )
}

// ── fsrsCard ⇐ payload (fsrs_card_codec.dart) ─────────────────────────────────

/**
 * Decode a pulled `fsrsCard` [record] into an [FsrsCard] (decode-only — the
 * derived card is never pushed, so there is no encode inverse). Only the derived
 * schedule fields are set; `reps`/`lapses`/`lastReview` are deliberately NOT set
 * (the derive does not carry them), so an upsert leaves the existing local values
 * untouched. Identity is the `(entityId, entityType)` composite, read from
 * `payload`.
 */
fun fsrsCardFromSyncRecord(record: SyncRecord): FsrsCard {
  val p = record.payload
  return FsrsCard(
    entityId = p["entityId"] as String,
    entityType = p["entityType"] as String,
    stability = (p["stability"] as Number).toDouble(),
    difficulty = (p["difficulty"] as Number).toDouble(),
    due = (p["due"] as Number).toLong(),
    fsrsState = (p["state"] as Number).toInt(),
  )
}
