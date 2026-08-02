# Add flows

## ADDED Requirements

### Requirement: Bytes-preserved, name-preserved import
Saving a move SHALL copy the source video through the media import pipeline:
the stored file is byte-identical to the source (no transcode), the original
name is recorded, the source file is never modified or deleted, and a SHA-256
contentHash is computed and stored on the move and asset manifest.

#### Scenario: Original untouched
- **WHEN** a video is imported from the photo library and the move is saved
- **THEN** the library asset is unmodified, the managed copy hashes equal to it, and the move row carries that hash

### Requirement: Content-hash dedup at pick time
The picker SHALL mark videos whose contentHash matches an existing move
(membership state slot) and, when such a video is selected, SHALL offer opening
the existing move instead of creating a duplicate. Proceeding anyway is allowed
only as an explicit user choice.

#### Scenario: Same file twice
- **WHEN** the user picks a video already backing move M
- **THEN** the flow offers M; accepting opens M and creates nothing new

### Requirement: Combo composition with beat grid
The combo flow SHALL compose an ordered sequence of existing moves, render the
beat-grid overlay proportional to per-step counts with a count axis and toggle,
and show a summary bar (moves, total counts, estimated time at 100 BPM). Saving
SHALL create the combo at status `idea` with its ComboMove rows in order.

#### Scenario: Grid mirrors counts
- **WHEN** steps [A(2), B(4)] are composed
- **THEN** B's grid block renders twice A's width and the summary reads 2 moves, 6 counts, 3.6s @100 BPM

### Requirement: Duplicate is provenance, not copy
Duplicating a combo SHALL create a new combo at status `idea` with copied
sequence and a journal row of kind `duplicate` naming the source — and SHALL NOT
copy any media bytes (video references stay references).

#### Scenario: Duplicate lineage
- **WHEN** combo C is duplicated to C′
- **THEN** C′'s journal opens with a `duplicate` row referencing C and both share the same underlying asset hashes
