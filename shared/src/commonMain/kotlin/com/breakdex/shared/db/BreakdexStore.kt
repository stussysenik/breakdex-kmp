package com.breakdex.shared.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The reactive domain store (store task 2.1).
 *
 * A thin, testable layer over [BreakdexDatabase]: every read surface is a [Flow]
 * that emits on relevant table changes (SQLDelight's `asFlow` subscribes to the
 * per-table notifications the generated queries already fire), and every write
 * marks [SyncLog] dirtiness *in the same transaction* so a rename and its
 * dirtiness flag commit atomically.
 *
 * The store knows nothing about *how* the bytes reach disk — it receives a
 * [BreakdexDatabase] by injection, so a shell wires a real driver while a test
 * wires an in-memory one. All timestamps are epoch-millis (see NOTES.md N1).
 */
class BreakdexStore(
    private val db: BreakdexDatabase,
    private val context: CoroutineContext = Dispatchers.Default,
) {

    // --- Library read surfaces -----------------------------------------------

    /** All live (non-deleted) moves, newest first. */
    fun watchMoves(): Flow<List<Move>> =
        db.atomsQueries.selectAllMoves().asFlow().mapToList(context).map { rows ->
            rows.map { it.toDomain() }
        }

    /** A single live move, or null if it doesn't exist / is deleted. */
    fun watchMove(id: String): Flow<Move?> =
        db.atomsQueries.selectMove(id).asFlow().mapToOneOrNull(context).map { it?.toDomain() }

    /**
     * All live combos with their steps. Emits whenever the combos table changes;
     * steps are re-read per emit (a non-suspend read inside [.map]).
     */
    fun watchCombos(): Flow<List<Combo>> =
        db.atomsQueries.selectAllCombos().asFlow().mapToList(context).map { rows ->
            rows.map { combo ->
                val steps = db.atomsQueries.selectComboMoves(combo.id).executeAsList()
                    .map { it.toDomain() }
                combo.toDomain(steps)
            }
        }

    /** A single live combo with steps, or null if it doesn't exist / is deleted. */
    fun watchCombo(id: String): Flow<Combo?> =
        db.atomsQueries.selectCombo(id).asFlow().mapToOneOrNull(context).map { row ->
            row?.let {
                val steps = db.atomsQueries.selectComboMoves(it.id).executeAsList()
                    .map { cm -> cm.toDomain() }
                it.toDomain(steps)
            }
        }

    // --- Write surfaces (same-transaction dirtiness) -------------------------

    /**
     * Insert or update a move, marking it dirty in [SyncLog] in the same
     * transaction. [changedAt] is the LWW clock for this write.
     */
    suspend fun upsertMove(move: Move, changedAt: Long) = db.transaction {
        // Compare-then-write (NOTES.md N2): no SQL upsert in the sqlite_3.18
        // dialect, so idempotency is enforced here. A re-insert of the same id
        // (e.g. a rename) updates in place instead of tripping the PK constraint.
        if (db.atomsQueries.moveExists(move.id).executeAsOne() > 0) {
            db.atomsQueries.updateMove(
                name = move.name,
                learning_state = move.learningState,
                category = move.category,
                video_path = move.videoPath,
                original_video_name = move.originalVideoName,
                managed_album_asset_id = move.managedAlbumAssetId,
                managed_album_filename = move.managedAlbumFilename,
                managed_album_name = move.managedAlbumName,
                archived_at = move.archivedAt,
                archive_reason = move.archiveReason,
                notes = move.notes,
                image_paths = move.imagePaths,
                content_hash = move.contentHash,
                count = move.count,
                video_file_size = move.videoFileSize,
                video_creation_date = move.videoCreationDate,
                created_at = move.createdAt,
                updated_at = move.updatedAt,
                deleted_at = move.deletedAt,
                id = move.id,
            )
        } else {
            db.atomsQueries.insertMove(
                id = move.id,
                name = move.name,
                learning_state = move.learningState,
                category = move.category,
                video_path = move.videoPath,
                original_video_name = move.originalVideoName,
                managed_album_asset_id = move.managedAlbumAssetId,
                managed_album_filename = move.managedAlbumFilename,
                managed_album_name = move.managedAlbumName,
                archived_at = move.archivedAt,
                archive_reason = move.archiveReason,
                notes = move.notes,
                image_paths = move.imagePaths,
                content_hash = move.contentHash,
                count = move.count,
                video_file_size = move.videoFileSize,
                video_creation_date = move.videoCreationDate,
                created_at = move.createdAt,
                updated_at = move.updatedAt,
                deleted_at = move.deletedAt,
            )
        }
        markDirty(move.id, "moves", "upsert", changedAt)
    }

    private suspend fun markDirty(entityId: String, entityTable: String, action: String, changedAt: Long) {
        // Compare-then-write (NOTES.md N2): sync_log's PK is
        // (entity_id, entity_table, action), so a second mutation of the same
        // entity before sync must refresh changed_at in place, not INSERT a
        // colliding row.
        if (db.mediaQueries.syncLogExists(entityId, entityTable, action).executeAsOne() > 0) {
            db.mediaQueries.updateSyncLog(
                changed_at = changedAt,
                synced = 0L,
                video_synced = 1L,
                entity_id = entityId,
                entity_table = entityTable,
                action = action,
            )
        } else {
            db.mediaQueries.insertSyncLog(
                entity_id = entityId,
                entity_table = entityTable,
                action = action,
                changed_at = changedAt,
                synced = 0L,
                video_synced = 1L,
            )
        }
    }
}
