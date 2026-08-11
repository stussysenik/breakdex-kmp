package com.breakdex.shared.db

/**
 * Atom domain types — the move -> combo -> set spine (store task 1.1).
 *
 * These are the in-memory representation the rest of the app reads/writes; the
 * SQLDelight generated classes (`com.breakdex.shared.db.Moves`, …) are the
 * on-disk form. Mappers between the two live in [AtomMappers]. Keeping the
 * domain types free of generated-code dependencies means a screen can import a
 * clean `Move` without dragging in SQLDelight.
 *
 * Timestamps are epoch-milliseconds (Long). See store NOTES.md N1.
 */

data class Move(
  val id: String,
  val name: String,
  val learningState: String = "NEW",
  val category: String = "default",
  val videoPath: String? = null,
  val originalVideoName: String? = null,
  val managedAlbumAssetId: String? = null,
  val managedAlbumFilename: String? = null,
  val managedAlbumName: String? = null,
  val archivedAt: Long? = null,
  val archiveReason: String? = null,
  val notes: String? = null,
  val imagePaths: String? = null,
  val contentHash: String? = null,
  val count: Long = 4,
  val videoFileSize: Long? = null,
  val videoCreationDate: Long? = null,
  val createdAt: Long,
  val updatedAt: Long? = null,
  val deletedAt: Long? = null,
)

data class ComboMove(
  val id: String,
  val sequenceIndex: Int,
  val comboId: String,
  val moveId: String,
  val count: Long = 1,
  val updatedAt: Long? = null,
  val deletedAt: Long? = null,
)

data class Combo(
  val id: String,
  val name: String,
  val notes: String? = null,
  val activeVideoPath: String? = null,
  val contentHash: String? = null,
  val status: String = "idea",
  val createdAt: Long,
  val updatedAt: Long? = null,
  val deletedAt: Long? = null,
  val steps: List<ComboMove> = emptyList(),
)

data class SetItem(
  val id: String,
  val setId: String,
  val itemType: String, // 'move' | 'combo' | 'set'
  val itemId: String,
  val position: Int,
)

data class BreakdexSet(
  val id: String,
  val name: String,
  val description: String? = null,
  val learningState: Int = 0,
  val createdAt: Long,
  val updatedAt: Long,
  val items: List<SetItem> = emptyList(),
)
