package com.breakdex.shared.db

/**
 * Notes & planning domain types — the move/combo journals and combo practice
 * plans (store task 1.3).
 *
 * Journals (MoveNoteEntry, ComboNoteEntry) are append-only ledgers; the domain
 * layer enforces no update/user-deletion of journal rows. ComboNoteEntry.kind is
 * one of jot | status | plan | duplicate. ComboPlan rows are deletable /
 * reorderable intentions.
 *
 * Timestamps are epoch-milliseconds (Long). See store NOTES.md N1.
 */

data class MoveNoteEntry(
  val id: String,
  val moveId: String,
  val body: String,
  val createdAt: Long,
  val updatedAt: Long? = null,
  val deletedAt: Long? = null,
)

data class ComboNoteEntry(
  val id: String,
  val comboId: String,
  val body: String,
  val kind: String = "jot",
  val videoPath: String? = null,
  val videoHash: String? = null,
  val createdAt: Long,
  val updatedAt: Long? = null,
  val deletedAt: Long? = null,
)

data class ComboPlan(
  val id: String,
  val comboId: String,
  val planDate: Long,
  val position: Int = 0,
  val createdAt: Long,
  val completedAt: Long? = null,
)

// --- Mappers ------------------------------------------------------------------

fun Move_note_entries.toDomain(): MoveNoteEntry = MoveNoteEntry(
  id = id,
  moveId = move_id,
  body = body,
  createdAt = created_at,
  updatedAt = updated_at,
  deletedAt = deleted_at,
)

fun Combo_note_entries.toDomain(): ComboNoteEntry = ComboNoteEntry(
  id = id,
  comboId = combo_id,
  body = body,
  kind = kind,
  videoPath = video_path,
  videoHash = video_hash,
  createdAt = created_at,
  updatedAt = updated_at,
  deletedAt = deleted_at,
)

fun Combo_plans.toDomain(): ComboPlan = ComboPlan(
  id = id,
  comboId = combo_id,
  planDate = plan_date,
  position = position.toInt(),
  createdAt = created_at,
  completedAt = completed_at,
)
