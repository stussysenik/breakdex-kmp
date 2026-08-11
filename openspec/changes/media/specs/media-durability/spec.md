# Media durability

## ADDED Requirements

### Requirement: The database declares storage truth
The store SHALL define where every file should be: the semantic path derived
from `Moves/{category}/{name}/` and the master path derived from
`.breakdex-master/videos/ab/cd/<contentHash>.mp4`. Materializers SHALL
reconcile disk to that declaration. Rename SHALL atomically move the semantic
file and update the manifest's `localPath` in the same transaction. `localPath`
is a hint, never identity — identity is `contentHash`.

#### Scenario: Rename heals paths
- **WHEN** a move is renamed or recategorized
- **THEN** the semantic file moves accordingly and playback resolves without re-import

#### Scenario: Materializer reconciles a drifted disk
- **WHEN** the manifest declares a semantic path that is absent from disk but the master exists
- **THEN** the next materialization pass re-creates the semantic copy from the master and logs the reconciliation as provenance

### Requirement: Self-healing resolution chain
Resolving a video SHALL follow exactly this chain, in order: (1) declared
semantic path exists → play it; else (2) materialize from the master into the
semantic path, then play; else (3) scan disk by contentHash/filename and, if a
byte-identical copy is found, register it as a copy and play; else (4) report a
typed `Ghost` state naming the best-known remote copy (provider + pointer).
Resolution SHALL never return a guessed path, and every healing step SHALL be
logged as provenance.

#### Scenario: Semantic copy lost
- **WHEN** the semantic file is deleted outside the app but the master copy exists
- **THEN** first playback re-materializes it and succeeds; the healing is logged as provenance

#### Scenario: Master lost, remote known
- **WHEN** neither the semantic copy nor the master exists but a verified remote copy is recorded
- **THEN** resolution reports `Ghost(provider, pointer)` and the surface offers on-demand download rather than a guessed local path

#### Scenario: Scan finds a stray byte-identical copy
- **WHEN** a file byte-identical to the contentHash exists outside the managed roots
- **THEN** the scan registers it as a verified copy, resolution succeeds, and the stray file is left in place (never silently deleted)

### Requirement: Guarded writes and layered cleanup
All media writes SHALL pass a single `WriteGuard` restricting them to the managed
roots (`Moves/`, `.breakdex-master/`, `.thumbs/`). A write outside these roots
SHALL fail with `WriteRejected(path)` and never partial-create. Cleanup SHALL run
in ordered layers: per-deletion prune → startup sweep → master prune →
category-dir cleanup. Each layer SHALL quarantine unknown files to
`Moves/Archive/` with a provenance event — never silently delete.

#### Scenario: Foreign file quarantined
- **WHEN** the sweep finds a file under `Moves/` referenced by no manifest row
- **THEN** it is moved to `Moves/Archive/` with a provenance event, and remains user-recoverable

#### Scenario: DB-orphaned file goes to lost+found
- **WHEN** the janitor's filesystem pass finds a file that is neither in the DB nor manifest-known by hash
- **THEN** it is moved to `Moves/.lost+found/` (never hard-deleted), and a manifest-known file is left in place for the hash-indexed heal lane

#### Scenario: Write outside managed roots is rejected
- **WHEN** code attempts to write a media file to a path outside the managed roots
- **THEN** the write guard rejects it before any bytes are written and no directory is created

#### Scenario: Layered cleanup ordering
- **WHEN** a move is deleted and later the startup sweep runs
- **THEN** the per-deletion prune retires the semantic copy first; the master prune then frees the master only if no other manifest references it, and the category-dir cleanup removes the now-empty category directory

### Requirement: Two-copy guard and circuit breaker
Local bytes SHALL be freed only when the asset has at least one verified
**non-local** copy (a verified remote copy to fall back on). Enforcement lives
in exactly one gatekeeper (`canDeleteLocal`); no other code path SHALL free
local bytes. Bulk operations affecting >25% of the library SHALL trip a
circuit breaker requiring explicit user confirmation before any mutation runs.

#### Scenario: Free space refuses under-replicated assets
- **WHEN** the Space Manager frees space and an asset's only verified copy is its local one
- **THEN** that asset's local bytes are kept and the surface explains why

#### Scenario: Breaker on bulk delete
- **WHEN** an operation would tombstone 30% of assets
- **THEN** nothing executes until the user confirms through the breaker prompt

#### Scenario: Gatekeeper is the only free path
- **WHEN** any code path attempts to delete a master or semantic copy
- **THEN** it routes through the single gatekeeper; a grep-gated check confirms no bypass exists

### Requirement: Backup fan-out through one port
Remote copies SHALL move exclusively through `AssetStorageProvider`
(upload / download / verify / deleteRemote), queued in `sync_operations` with
retry limits and progress. Providers are opt-in and off by default. Deleting an
entity SHALL enqueue remote deletion of its orphaned copies per cleanup policy.
On-demand download SHALL restore a freed asset when its surface is opened.

#### Scenario: Verified means re-hashed
- **WHEN** an upload completes
- **THEN** the copy is marked `verified` only after a hash/etag check against the remote, and copyCount increments exactly then

#### Scenario: Provider off by default
- **WHEN** a fresh install runs its first cleanup pass
- **THEN** no upload is enqueued and no network is touched until the user enables a provider

#### Scenario: On-demand download restores a freed asset
- **WHEN** the user opens a surface whose local bytes were freed but a verified remote copy exists
- **THEN** a download is enqueued and the surface transitions from `Ghost` to playable without a full re-import

### Requirement: Asset manifest is the single source of byte truth
Every media asset SHALL be described by exactly one manifest row keyed by its
primary key `contentHash`:
`{contentHash, byteCount, mimeType, durationMs, width, height, copyCount,
localPath?, localVerifiedAt?, trimOf?, deletedAt?, tombstoneReason?,
createdAt, updatedAt}`. `localPath` is a relative hint, never identity. Copies
SHALL be a closed set of `AssetCopy { copyId, kind: local | remote, provider?,
pointer?, remoteEtag?, status, verifiedAt? }` where `status` follows the closed
lifecycle `pending → uploading → verified → failed → deleted`. The manifest row,
its copies, and the move reference SHALL be mutated in one transaction; a
manifest with zero copies and no move reference is a ghost and SHALL be reaped
by cleanup.

#### Scenario: Copy status follows the closed lifecycle
- **WHEN** an upload begins, succeeds, and later the remote is purged
- **THEN** the copy's status traverses `pending → uploading → verified → deleted`, and no other status values are valid

#### Scenario: Manifest and copies change atomically
- **WHEN** a remote copy is verified
- **THEN** the copy row becomes `status = verified` and the manifest `copyCount` increments in the same transaction, so no observer sees an inconsistent count

#### Scenario: Orphaned manifest is reaped
- **WHEN** a manifest row has no move reference and zero copies
- **THEN** the startup sweep deletes the manifest row and logs a provenance event, never leaving a dangling row

### Requirement: Soft-delete, grace, and tombstone reasons
Deleting an asset SHALL soft-delete the manifest (set `deletedAt`, retain bytes)
and start a 30-day grace period; within grace, restore clears `deletedAt`. After
grace, the manifest is tombstoned with a reason from the closed set
`AssetTombstoneReason: user | replaced | corrupted`. Tombstoned manifests are
hidden from all surfaces and their bytes become eligible for the two-copy
guard. A tombstone SHALL NOT cross the sync contract — only the pointer + hash
do, per sync.v1.

#### Scenario: Restore within grace
- **WHEN** the user deletes a move's video and restores it within 30 days
- **THEN** `deletedAt` is cleared, the manifest is visible again, and no bytes are re-fetched

#### Scenario: Post-grace tombstone carries a reason
- **WHEN** the 30 days elapse without restore
- **THEN** the manifest is tombstoned as `user`, hidden from surfaces, and its bytes are freed only if the two-copy guard permits

#### Scenario: Replaced by trim
- **WHEN** a trim creates a new asset for a move
- **THEN** the prior asset is tombstoned with reason `replaced` and remains eligible for cleanup independently of the new asset

#### Scenario: Corrupted master is tombstoned
- **WHEN** a master copy fails its integrity re-hash
- **THEN** the asset is tombstoned as `corrupted`, hidden from surfaces, and a verified remote copy (if any) is retained for recovery
