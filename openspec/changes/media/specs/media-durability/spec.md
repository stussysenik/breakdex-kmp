# Media durability

## ADDED Requirements

### Requirement: The database declares storage truth
The store SHALL define where every file should be (semantic path derived from
category/name + master path derived from contentHash); materializers reconcile
disk to that declaration. Rename SHALL atomically move the semantic file.
`localPath` is a hint, never identity — identity is contentHash.

#### Scenario: Rename heals paths
- **WHEN** a move is renamed or recategorized
- **THEN** the semantic file moves accordingly and playback resolves without re-import

### Requirement: Self-healing resolution chain
Resolving a video SHALL try: declared path exists → play; else materialize from
master; else scan disk by hash/filename; else report a typed ghost state naming
the best-known remote copy. Resolution SHALL never return a guessed path.

#### Scenario: Semantic copy lost
- **WHEN** the semantic file is deleted outside the app but the master copy exists
- **THEN** first playback re-materializes it and succeeds; the healing is logged as provenance

### Requirement: Guarded writes and layered cleanup
All media writes SHALL pass a write guard restricting them to the managed roots
(`Moves/`, `.breakdex-master/`, `.thumbs/`). Cleanup SHALL run in layers
(per-deletion prune, startup sweep, master prune, category-dir cleanup) and
SHALL quarantine unknown files to `Moves/Archive/` — never silently delete.

#### Scenario: Foreign file quarantined
- **WHEN** the sweep finds a file under `Moves/` referenced by no manifest row
- **THEN** it is moved to `Moves/Archive/` with a provenance event, and remains user-recoverable

### Requirement: Two-copy guard and circuit breaker
Local bytes SHALL be freed only when the manifest shows ≥2 verified copies
(`copyCount ≥ 2`, each copy `verified`). Enforcement lives in exactly one
gatekeeper. Bulk operations affecting >25% of the library SHALL trip a circuit
breaker requiring explicit user confirmation.

#### Scenario: Free space refuses under-replicated assets
- **WHEN** the Space Manager frees space and an asset has one verified copy
- **THEN** that asset's local bytes are kept and the surface explains why

#### Scenario: Breaker on bulk delete
- **WHEN** an operation would tombstone 30% of assets
- **THEN** nothing executes until the user confirms through the breaker prompt

### Requirement: Backup fan-out through one port
Remote copies SHALL move exclusively through `AssetStorageProvider`
(upload / download / verify / deleteRemote), queued in sync_operations with
retry limits and progress. Providers are opt-in and off by default; deleting an
entity SHALL enqueue remote deletion of its orphaned copies per cleanup policy.
On-demand download SHALL restore a freed asset when its surface is opened.

#### Scenario: Verified means re-hashed
- **WHEN** an upload completes
- **THEN** the copy is marked `verified` only after a hash/etag check against the remote, and copyCount increments exactly then
