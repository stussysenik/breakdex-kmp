package com.breakdex.shared.db

/**
 * Media & durability domain types — the content-addressable asset manifest,
 * per-provider copies, sync queue/providers/log, and provenance ledger
 * (store task 1.5).
 *
 * AssetManifest is keyed by contentHash (SHA-256 hex). SyncLog marks entity
 * dirtiness for the sync engine (every synced mutation upserts a row in the
 * same transaction). ProvenanceEvent is an append-only lifecycle ledger.
 *
 * Timestamps are epoch-milliseconds (Long). See store NOTES.md N1.
 */

data class AssetManifest(
  val contentHash: String,
  val fileSizeBytes: Long,
  val mimeType: String = "video/mp4",
  val durationMs: Long? = null,
  val width: Int? = null,
  val height: Int? = null,
  val localPath: String? = null,
  val localVerifiedAt: Long? = null,
  val sourceType: String,
  val sourceName: String? = null,
  val importedAt: Long,
  val deletedAt: Long? = null,
  val tombstoneReason: String? = null,
  val copyCount: Int = 1,
  val lastSyncAt: Long? = null,
)

data class AssetCopy(
  val id: String,
  val contentHash: String,
  val provider: String,
  val remotePath: String? = null,
  val remoteEtag: String? = null,
  val verifiedAt: Long? = null,
  val status: String = "pending",
  val uploadProgress: Double? = null,
  val errorMessage: String? = null,
  val createdAt: Long,
  val updatedAt: Long,
)

data class SyncProvider(
  val id: String,
  val providerType: String,
  val displayName: String,
  val enabled: Boolean = true,
  val configJson: String? = null,
  val quotaBytes: Long? = null,
  val usedBytes: Long? = null,
  val lastAuthAt: Long? = null,
  val createdAt: Long,
)

data class SyncOperation(
  val id: String,
  val contentHash: String,
  val providerId: String,
  val operationType: String,
  val status: String = "queued",
  val priority: Int = 0,
  val retryCount: Int = 0,
  val maxRetries: Int = 3,
  val errorMessage: String? = null,
  val bytesTransferred: Long = 0,
  val totalBytes: Long = 0,
  val createdAt: Long,
  val startedAt: Long? = null,
  val completedAt: Long? = null,
)

data class SyncLog(
  val entityId: String,
  val entityTable: String,
  val action: String,
  val changedAt: Long,
  val synced: Boolean = false,
  val videoSynced: Boolean = true,
)

data class ProvenanceEvent(
  val id: String,
  val entityType: String,
  val entityId: String,
  val eventType: String,
  val timestamp: Long,
  val metadata: String? = null,
)

// --- Mappers ------------------------------------------------------------------

fun Asset_manifest.toDomain(): AssetManifest = AssetManifest(
  contentHash = content_hash,
  fileSizeBytes = file_size_bytes,
  mimeType = mime_type,
  durationMs = duration_ms,
  width = width?.toInt(),
  height = height?.toInt(),
  localPath = local_path,
  localVerifiedAt = local_verified_at,
  sourceType = source_type,
  sourceName = source_name,
  importedAt = imported_at,
  deletedAt = deleted_at,
  tombstoneReason = tombstone_reason,
  copyCount = copy_count.toInt(),
  lastSyncAt = last_sync_at,
)

fun Asset_copies.toDomain(): AssetCopy = AssetCopy(
  id = id,
  contentHash = content_hash,
  provider = provider,
  remotePath = remote_path,
  remoteEtag = remote_etag,
  verifiedAt = verified_at,
  status = status,
  uploadProgress = upload_progress,
  errorMessage = error_message,
  createdAt = created_at,
  updatedAt = updated_at,
)

fun Sync_providers.toDomain(): SyncProvider = SyncProvider(
  id = id,
  providerType = provider_type,
  displayName = display_name,
  enabled = enabled != 0L,
  configJson = config_json,
  quotaBytes = quota_bytes,
  usedBytes = used_bytes,
  lastAuthAt = last_auth_at,
  createdAt = created_at,
)

fun Sync_operations.toDomain(): SyncOperation = SyncOperation(
  id = id,
  contentHash = content_hash,
  providerId = provider_id,
  operationType = operation_type,
  status = status,
  priority = priority.toInt(),
  retryCount = retry_count.toInt(),
  maxRetries = max_retries.toInt(),
  errorMessage = error_message,
  bytesTransferred = bytes_transferred,
  totalBytes = total_bytes,
  createdAt = created_at,
  startedAt = started_at,
  completedAt = completed_at,
)

fun Sync_log.toDomain(): SyncLog = SyncLog(
  entityId = entity_id,
  entityTable = entity_table,
  action = action,
  changedAt = changed_at,
  synced = synced != 0L,
  videoSynced = video_synced != 0L,
)

fun Provenance_events.toDomain(): ProvenanceEvent = ProvenanceEvent(
  id = id,
  entityType = entity_type,
  entityId = entity_id,
  eventType = event_type,
  timestamp = timestamp,
  metadata = metadata,
)
