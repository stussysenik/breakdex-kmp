package com.breakdex.shared.sync

/**
 * sync.v1 metadata-sync model layer (store task 2.2).
 *
 * The payload codecs ([SyncCodecs]) map a domain entity ⇄ a plain
 * `Map<String, Any?>` — the provider-neutral body that rides inside a
 * [SyncRecord]. The map shape is the contract: it is exactly what the Flutter
 * codecs (`breakdex-flutter/lib/core/sync/codecs/`) write, transcribed field by
 * field, so both clients produce byte-identical payloads for the same entity.
 *
 * Design invariants, all enforced here:
 *  - **Clock + identity split out.** The LWW clock ([SyncRecord.updatedAt]) and
 *    the row id ([SyncRecord.id]) live on the record, never inside the payload.
 *    The codec encode/decode pairs are inverses over the payload alone.
 *  - **Epoch-millis Long** for every payload timestamp (store NOTES.md N1).
 *    The wire envelope serializes [SyncRecord.updatedAt] to an ISO-8601 string at
 *    the transport boundary; that conversion is the sync engine's job, not the
 *    codec's.
 *  - **Map-based payloads** (`Map<String, Any?>`) so a field the client does not
 *    model is preserved verbatim on a later push — the contract's unknown-field
 *    passthrough rule. A fixed data class would silently drop it.
 *
 * All timestamps are epoch-millis (Long). See store NOTES.md N1.
 */

/**
 * The closed set of synced entity types (sync.v1 contract). This is only the
 * type tag that rides on the envelope; the payload schema for each is the codec
 * in [SyncCodecs]. The set is additive-only — see the contract spec.
 */
enum class SyncEntityType {
  MOVE,
  COMBO,
  COMBO_MOVE,
  DECK,
  DECK_MOVE,
  MOVE_NOTE_ENTRY,
  COMBO_NOTE_ENTRY,
  REVIEW_EVENT,
  FSRS_CARD,
}

/**
 * A record to be synced — the pre-envelope representation of one entity.
 *
 * [payload] is the descriptive body per the entity's schema (a plain map, so
 * unknown fields pass through verbatim). [updatedAt] is the last-writer-wins
 * clock and [clientOpId] is the idempotency key; both are split out of the
 * payload exactly as the Flutter codecs do.
 */
data class SyncRecord(
  val id: String,
  val type: SyncEntityType,
  val payload: Map<String, Any?>,
  val updatedAt: Long,
  val clientOpId: String,
)

/**
 * A soft-delete marker. Removal is a tombstone, never a hard-delete, so user
 * state is recoverable and reconcilable across clients.
 */
data class SyncTombstone(
  val id: String,
  val type: SyncEntityType,
  val deletedAt: Long,
  val clientOpId: String,
)

/**
 * A batch of changes for one entity type, returned by a sync pull. [cursor] is
 * an opaque high-water mark to pass to the next pull so the client fetches only
 * what changed since the last reconcile.
 */
data class SyncDelta(
  val upserts: List<SyncRecord>,
  val deletes: List<SyncTombstone>,
  val cursor: String? = null,
) {
  val isEmpty: Boolean get() = upserts.isEmpty() && deletes.isEmpty()
}
