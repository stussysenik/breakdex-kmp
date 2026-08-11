package com.breakdex.shared.db

/**
 * Progress domain types — labs, milestones, achievements, aura links/presets
 * (store task 1.4).
 *
 * Achievement tiers are forward-only (seed -> sprouting -> growing -> mastered)
 * and never regress; the domain layer enforces this. Aura links are directed
 * move->move affinities (natural | possible | stretch).
 *
 * Timestamps are epoch-milliseconds (Long). See store NOTES.md N1.
 */

data class Lab(
  val id: String,
  val name: String,
  val labType: String = "project",
  val status: String = "idea",
  val notes: String? = null,
  val createdAt: Long,
  val updatedAt: Long,
)

data class LabMove(
  val labId: String,
  val moveId: String,
  val sequenceIndex: Int,
  val addedAt: Long,
)

data class LabEntry(
  val id: String,
  val labId: String? = null,
  val content: String,
  val videoPath: String? = null,
  val createdAt: Long,
)

data class Milestone(
  val id: String,
  val labId: String,
  val title: String,
  val notes: String? = null,
  val completedAt: Long? = null,
  val createdAt: Long,
)

/** Achievement tier — forward-only. */
val achievementTiers = listOf("seed", "sprouting", "growing", "mastered")

data class Achievement(
  val id: String,
  val moveId: String,
  val tier: String,
  val unlockedAt: Long,
  val createdAt: Long,
)

data class AuraLink(
  val fromMoveId: String,
  val toMoveId: String,
  val affinity: String,
  val notes: String? = null,
  val createdAt: Long,
)

data class AuraPreset(
  val id: String,
  val name: String,
  val isDefault: Boolean = false,
  val createdAt: Long,
)

// --- Mappers ------------------------------------------------------------------

fun Labs.toDomain(): Lab = Lab(
  id = id,
  name = name,
  labType = lab_type,
  status = status,
  notes = notes,
  createdAt = created_at,
  updatedAt = updated_at,
)

fun Lab_moves.toDomain(): LabMove = LabMove(
  labId = lab_id,
  moveId = move_id,
  sequenceIndex = sequence_index.toInt(),
  addedAt = added_at,
)

fun Lab_entries.toDomain(): LabEntry = LabEntry(
  id = id,
  labId = lab_id,
  content = content,
  videoPath = video_path,
  createdAt = created_at,
)

fun Milestones.toDomain(): Milestone = Milestone(
  id = id,
  labId = lab_id,
  title = title,
  notes = notes,
  completedAt = completed_at,
  createdAt = created_at,
)

fun Achievements.toDomain(): Achievement = Achievement(
  id = id,
  moveId = move_id,
  tier = tier,
  unlockedAt = unlocked_at,
  createdAt = created_at,
)

fun Aura_links.toDomain(): AuraLink = AuraLink(
  fromMoveId = from_move_id,
  toMoveId = to_move_id,
  affinity = affinity,
  notes = notes,
  createdAt = created_at,
)

fun Aura_presets.toDomain(): AuraPreset = AuraPreset(
  id = id,
  name = name,
  isDefault = is_default != 0L,
  createdAt = created_at,
)
