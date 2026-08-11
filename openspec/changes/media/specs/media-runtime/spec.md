# Media runtime

## ADDED Requirements

### Requirement: Import is atomic and content-addressed
Import SHALL hash the source (SHA-256), run the import gate, copy verified
bytes directly into the content-addressed master
(`.breakdex-master/videos/<sha256>.mp4`), re-hash the master to confirm
integrity, then create the semantic-path materialization and thumbnail and
write the manifest row + move reference in one logical commit. The manifest row
is written only after the master copy is verified. A mid-flight crash may leave
an orphaned master file; the startup sweep/janitor SHALL remove or quarantine
it, and no move SHALL reference an uncommitted asset.

#### Scenario: Crash mid-import
- **WHEN** the process dies after bytes are copied but before commit
- **THEN** on next launch no move references the asset and the startup sweep/janitor removes or quarantines the stray master bytes

#### Scenario: Hash mismatch aborts import
- **WHEN** the master copy's re-hash differs from the source contentHash
- **THEN** the master copy is discarded, no manifest row is written, and the import resolves to `Failed(HashMismatch)`

#### Scenario: Thumbnail failure does not fail import
- **WHEN** the master copy succeeds but thumbnail generation throws
- **THEN** the import still resolves to `Completed(contentHash)`, the asset is playable, and the thumbnail is reattempted lazily on next access

### Requirement: Import gate short-circuits duplicates and blocks invalid sources
Before copying, import SHALL evaluate a sealed `GateResult`: `GateAllowed`,
`GateDuplicateContent(existingHash)` (clean early-return — resolves to the
existing asset, no re-copy, no new master), `GateNameConflict`, or
`GateBlocked(reason)` (e.g. an iCloud file not yet downloaded — retryable). A
blocked or name-conflict result SHALL map to a typed `ImportFailure`; a
duplicate SHALL NOT be a failure.

#### Scenario: Duplicate content short-circuits
- **WHEN** the imported bytes hash to a contentHash already in the master
- **THEN** the gate returns `GateDuplicateContent`, no bytes are copied, and the import resolves to the existing asset

#### Scenario: Not-downloaded cloud file is blocked, retryable
- **WHEN** the source is an iCloud file that is not yet local
- **THEN** the gate returns `GateBlocked(NotDownloaded)`, the import resolves to `Failed(GateBlocked)`, and a later retry can succeed once the file is local

### Requirement: Import exposes a closed state machine
Import progress SHALL be modeled as a sealed type `ImportState`:
`Idle`, `Hashing`, `GateCheck`, `Copying`, `Verifying`,
`RecordingManifest`, `Complete(contentHash)`, `Failed(reason: ImportFailure)`.
`ImportFailure` SHALL be `HashMismatch | GateBlocked | NameConflict | CopyFailed
| Cancelled`. Surfaces SHALL observe state as a Flow and never poll; a `Failed`
terminal state SHALL be retryable from `Idle`, never from a partial write.

#### Scenario: Progress surfaces during a large import
- **WHEN** a 400 MB clip is imported
- **THEN** the surface shows a determinate progress value that only advances through `Hashing` → `Copying` → `Verifying`, and cancellation mid-copy resolves to `Cancelled` with the master bytes cleaned

### Requirement: Content identity, not path, deduplicates
Two imports with equal `contentHash` SHALL resolve to the same asset; the store
SHALL keep exactly one master copy and one manifest row keyed by
`contentHash` (the primary key), and the move reference SHALL point at that
shared asset. `localPath` is a hint, never identity — identity is `contentHash`.

#### Scenario: Re-importing an existing clip
- **WHEN** the user imports a clip whose hash already exists in the master
- **THEN** no new bytes are written; the move reference is linked to the existing manifest, and copyCount is unchanged

### Requirement: Single playing surface
At most one media surface SHALL play at a time, coordinated centrally by one
`PlaybackCoordinator`: starting playback anywhere pauses the previous surface;
navigation covers, branch switches, supersedes, and backgrounding pause the
current one. The coordinator SHALL expose the active surface id and a sealed
`PlayerState` per surface: `Idle | Loading | Playing | Paused | Failed`.

#### Scenario: Second player preempts
- **WHEN** a Study-card video is playing and the user opens a move detail and plays its video
- **THEN** the card's playback is paused before the detail playback starts, and the coordinator reports exactly one active surface

#### Scenario: Backgrounding pauses playback
- **WHEN** the app is backgrounded while a video plays
- **THEN** the active surface is paused before the background transition completes and resumes only on explicit user action, not automatically on foreground

#### Scenario: End of playback releases the surface
- **WHEN** a video reaches its end
- **THEN** the coordinator marks that surface `Idle` and the active-surface slot is free for the next playback request

#### Scenario: Fullscreen transition suppresses auto-pause
- **WHEN** a player pushes a fullscreen route
- **THEN** it suppresses the next navigation pause so playback continues across the route boundary; a normal navigation push without suppression pauses playback

### Requirement: Trim preserves the master
Trim SHALL operate per platform seam and write its result as a new asset
(new hash, new manifest row); the source asset's bytes are never modified. The
move reference SHALL be re-pointed at the new asset. Platforms without a trim
actual SHALL resolve trim to `Unavailable` — visible degradation, no crash.

#### Scenario: Trim is additive
- **WHEN** a move's video is trimmed
- **THEN** a new hash backs the move, and the original hash remains resolvable until normal cleanup rules retire it

#### Scenario: Trim on an already-trimmed asset
- **WHEN** the user trims a video that is itself the product of a prior trim
- **THEN** a third asset is created, the move reference moves to it, and both prior assets remain until cleanup retires them

#### Scenario: Trim unsupported is visible, not fatal
- **WHEN** the platform has no trim actual
- **THEN** the trim control is shown disabled with an explanatory label, and attempting trim resolves to `Unavailable` without throwing

### Requirement: Export/share routes through a shell seam
Per-move export and share SHALL route exclusively through one `MediaShell`
seam (`export(assetId, range?)`, `share(assetId, range?)`) that produces a
platform-appropriate surface. The runtime SHALL not embed share-sheet or
activity-view logic. A shell failure SHALL surface as `Failed(ShellUnavailable)`
on the affected surface, not as an uncaught exception.

#### Scenario: Share invokes the platform surface
- **WHEN** the user taps share on a move's video
- **THEN** the shell seam is invoked with the asset id and current trim range, and no share-sheet logic lives in the runtime layer
