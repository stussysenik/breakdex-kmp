package com.breakdex.shared.db

/**
 * On-disk (generated) <-> domain mapping for the atom types.
 *
 * These are pure functions — no clock, no I/O — so they are trivially testable
 * and stay out of the way of the reactive read surfaces (store task 2.1).
 */

// --- Move ---------------------------------------------------------------------

fun Moves.toDomain(): Move = Move(
  id = id,
  name = name,
  learningState = learning_state,
  category = category,
  videoPath = video_path,
  originalVideoName = original_video_name,
  managedAlbumAssetId = managed_album_asset_id,
  managedAlbumFilename = managed_album_filename,
  managedAlbumName = managed_album_name,
  archivedAt = archived_at,
  archiveReason = archive_reason,
  notes = notes,
  imagePaths = image_paths,
  contentHash = content_hash,
  count = count,
  videoFileSize = video_file_size,
  videoCreationDate = video_creation_date,
  createdAt = created_at,
  updatedAt = updated_at,
  deletedAt = deleted_at,
)

// --- ComboMove ----------------------------------------------------------------

fun Combo_moves.toDomain(): ComboMove = ComboMove(
  id = id,
  sequenceIndex = sequence_index.toInt(),
  comboId = combo_id,
  moveId = move_id,
  count = count,
  updatedAt = updated_at,
  deletedAt = deleted_at,
)

// --- Combo --------------------------------------------------------------------

fun Combos.toDomain(steps: List<ComboMove> = emptyList()): Combo = Combo(
  id = id,
  name = name,
  notes = notes,
  activeVideoPath = active_video_path,
  contentHash = content_hash,
  status = status,
  createdAt = created_at,
  updatedAt = updated_at,
  deletedAt = deleted_at,
  steps = steps,
)

// --- SetItem ------------------------------------------------------------------

fun Set_items.toDomain(): SetItem = SetItem(
  id = id,
  setId = set_id,
  itemType = item_type,
  itemId = item_id,
  position = position.toInt(),
)

// --- BreakdexSet --------------------------------------------------------------

fun Sets.toDomain(items: List<SetItem> = emptyList()): BreakdexSet = BreakdexSet(
  id = id,
  name = name,
  description = description,
  learningState = learning_state.toInt(),
  createdAt = created_at,
  updatedAt = updated_at,
  items = items,
)
