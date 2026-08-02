# Media runtime

## ADDED Requirements

### Requirement: Import is atomic and content-addressed
Import SHALL copy bytes to the content-addressed master, hash-verify the copy,
create the semantic-path materialization and thumbnail, and write the manifest
row + move reference in one logical commit. Any failure SHALL leave no partial
reference (staged temp files are cleaned or quarantined, never linked).

#### Scenario: Crash mid-import
- **WHEN** the process dies after bytes are copied but before commit
- **THEN** on next launch no move references the asset and the startup sweep removes or quarantines the stray bytes

### Requirement: Single playing surface
At most one media surface SHALL play at a time, coordinated centrally: starting
playback anywhere pauses the previous surface; navigation covers, branch
switches, and supersedes pause the current one.

#### Scenario: Second player preempts
- **WHEN** a Study-card video is playing and the user opens a move detail and plays its video
- **THEN** the card's playback is paused before the detail playback starts

### Requirement: Trim preserves the master
Trim SHALL operate per platform seam and write its result as a new asset
(new hash, new manifest row); the source asset's bytes are never modified.
Platforms without a trim actual SHALL show the capability as unavailable —
visible degradation, no crash.

#### Scenario: Trim is additive
- **WHEN** a move's video is trimmed
- **THEN** a new hash backs the move, and the original hash remains resolvable until normal cleanup rules retire it
