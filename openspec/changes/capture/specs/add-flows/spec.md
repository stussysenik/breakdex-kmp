# Add flows

## ADDED Requirements

### Requirement: Add fork and import sources
The Add surface SHALL fork **Create Move** vs **Create Combo** as a list choice
and offer three video sources — **camera** (record in-app), **photo library**
(PHPicker / photo library), and **files** (document picker) — all routing
through one import pipeline so the stored asset is source-agnostic. The fork
choice is reversible until save; switching forks discards only in-memory draft
state and never persists a row. On platforms where capture/import is
unavailable, every source SHALL be disabled with a visible notice — never a
silent no-op.

#### Scenario: Three sources, one pipeline
- **WHEN** the user records via camera, picks from photos, and imports from
  files (three separate moves)
- **THEN** each stored asset is byte-identical to its source, carries a
  contentHash, and reads back through the identical read path regardless of
  source

#### Scenario: Fork switch discards only draft state
- **WHEN** the user begins a move draft, switches the fork to combo, then back
  to move
- **THEN** no move or combo row is persisted and the source video is untouched

#### Scenario: Capture unavailable degrades visibly
- **WHEN** the app runs on a platform without capture/import support
- **THEN** all three source tiles are disabled and an explicit "unavailable"
  notice is shown; tapping a tile does nothing

### Requirement: Bytes-preserved, name-preserved import
Saving a move SHALL copy the source video through the media import pipeline:
the stored file is byte-identical to the source (no transcode), the original
file name is recorded verbatim, the source file is never modified or deleted,
and a SHA-256 contentHash is computed and stored on both the move and the asset
manifest. Import is atomic: the move row, asset manifest row, and contentHash
commit together, so a failure mid-import leaves no orphan asset or half-written
row.

#### Scenario: Original untouched
- **WHEN** a video is imported from the photo library and the move is saved
- **THEN** the library asset is unmodified, the managed copy hashes equal to it,
  and the move row carries that hash

#### Scenario: Name preserved verbatim
- **WHEN** a source file named `my windmill.MOV` is imported
- **THEN** the move's recorded original name is exactly `my windmill.MOV`
  including case and extension

#### Scenario: Import is all-or-nothing
- **WHEN** a crash occurs after the file copy but before the row commits
- **THEN** on restart no orphan asset or half-written move row exists for the
  attempt

### Requirement: Move metadata and name uniqueness
The move flow SHALL capture **name** (normalized, unique per library),
**category**, **count** (1–32, default 4), and **learning state**. A name that
collides with an existing move after normalization SHALL be rejected with an
inline error and the save is blocked — the user must change the name to
proceed. Count below 1 or above 32 SHALL be clamped at the boundary before
save.

#### Scenario: Name normalization and uniqueness
- **WHEN** the user enters `  my_move--test  ` and no move named `my move test`
  exists
- **THEN** the name is normalized and saved; if a move with that normalized name
  already exists, an inline "name taken" error appears and save is blocked

#### Scenario: Count clamps at the boundaries
- **WHEN** the user attempts to set the count to 0 and to 33
- **THEN** the value is clamped to 1 and 32 respectively and save proceeds

#### Scenario: Default count on save
- **WHEN** a move is saved without the user touching the count control
- **THEN** the stored count is 4

### Requirement: Content-hash dedup at pick time
The picker SHALL build a **membership index** (by managed-asset id and by
content hash) of existing moves and mark each candidate's membership state.
Selecting a video whose hash matches an existing move SHALL offer **Open
existing move** vs **Import again**; opening navigates to that move and creates
nothing, while importing again requires the explicit choice and proceeds to a
normal import. A match against a move that is also a combo member still offers
the existing move. Photo-library assets (no local path to hash) are an honest
miss and are never falsely marked as existing.

#### Scenario: Same file twice
- **WHEN** the user picks a video already backing move M
- **THEN** the flow offers M; accepting opens M and creates nothing new

#### Scenario: Re-import requires explicit choice
- **WHEN** the user picks a video already backing move M and dismisses the offer
- **THEN** a second, deliberate "Import again" choice is required before a
  second move row is created

#### Scenario: Combo-member hash still dedups
- **WHEN** the user picks a video backing move M, which is also a step in combo C
- **THEN** the flow offers M exactly as for any other existing move

#### Scenario: Photo-library asset is an honest miss
- **WHEN** a photo-library asset is selected
- **THEN** it is never falsely marked "already in Breakdex" and imports straight
  through

### Requirement: Picker tile four-slot model
Every picker tile SHALL render exactly four information slots: (1) duration
badge (`m:ss`, omitted when unknown), (2) display name (original file name),
(3) single secondary fact — file size in MB preferred, else capture date,
omitted when neither is known — and (4) the membership-state badge (shown only
when the asset backs an existing move). The membership badge SHALL be visually
distinct from the selection check so the two never read as one badge.

#### Scenario: Four slots render
- **WHEN** a local video with known size and duration is shown
- **THEN** the tile shows a duration badge, the file name, the size, and — if it
  backs a move — the membership badge

#### Scenario: Unknown facts are omitted, not padded
- **WHEN** a photo-library asset has no known size or date
- **THEN** the secondary-fact slot is empty and the tile shows no placeholder
  text

#### Scenario: Membership badge distinct from selection
- **WHEN** a tile both backs a move and is selected
- **THEN** the membership badge and the selection check are separately visible
  and distinguishable

### Requirement: Combo composition with beat grid
The combo flow SHALL compose an ordered sequence of existing moves (by
reference, never copying media), render the beat-grid overlay with per-step
blocks whose width is proportional to each step's count (flex = count), a
per-beat tick row with every 4th beat emphasized, and a summary bar (move count
and total beat count). Per-step count SHALL be clamped 1–16. Reordering steps
SHALL reindex ComboMove rows without recreating them. Saving SHALL create the
combo at status `idea` with its ComboMove rows written in `sequenceIndex`
order.

#### Scenario: Grid mirrors counts
- **WHEN** steps [A(2), B(4)] are composed
- **THEN** B's grid block renders twice A's width and the summary reads 2 moves,
  6 beats total

#### Scenario: Save writes ordered ComboMove rows
- **WHEN** a combo of steps [A, B, C] is saved
- **THEN** three ComboMove rows exist with sequenceIndex 0, 1, 2 and the combo
  status is `idea`

#### Scenario: Reorder reindexes without duplicating
- **WHEN** the user reorders [A, B, C] to [C, A, B] and saves
- **THEN** the same three ComboMove rows are updated to sequenceIndex
  C=0, A=1, B=2; no extra rows are created

#### Scenario: Combo-step count clamps at 16
- **WHEN** the user attempts to raise a step's count to 17
- **THEN** the value is clamped to 16

### Requirement: Duplicate is provenance, not copy
Duplicating a combo SHALL create a new combo at status `idea` with a copied
sequence (new ComboMove ids, same `moveId` references, re-indexed from zero)
and a journal row of kind `duplicate` naming the source combo — and SHALL NOT
copy any media bytes; video references stay references to the same underlying
assets and hashes. The `duplicate` journal row is immutable and is the first
entry in the new combo's journal.

#### Scenario: Duplicate lineage
- **WHEN** combo C is duplicated to C′
- **THEN** C′'s journal opens with a `duplicate` row referencing C, the sequence
  copies in order, and both share the same underlying asset hashes

#### Scenario: Source rename does not alter the duplicate's journal
- **WHEN** combo C is renamed after C′ is created from it
- **THEN** C′'s `duplicate` row still shows the source name captured at duplicate
  time

### Requirement: Flow-order preference
The move flow SHALL honor the `addFlowOrder` preference
(`afterMetadata` "Details first" | `editWhileAdding` "Trim first"), default
`afterMetadata`. `editWhileAdding` SHALL route the picked clip through the
editor before metadata and adopt the edited path (falling back to the picked
path if the editor is cancelled); `afterMetadata` SHALL keep the picked path
and defer editing. Both orders converge on an identical move record. An
absent/unknown preference value SHALL fall back to `afterMetadata`.

#### Scenario: afterMetadata defers editing
- **WHEN** the preference is `afterMetadata` and the user adds a move
- **THEN** the picked clip goes straight to metadata and editing is deferred to
  move detail

#### Scenario: editWhileAdding trims first
- **WHEN** the preference is `editWhileAdding` and the user adds a move
- **THEN** the clip opens in the editor first; on confirm the edited clip
  proceeds to metadata, and on cancel the original picked clip is used

#### Scenario: Unknown preference falls back
- **WHEN** the stored preference value is missing or unrecognized
- **THEN** the flow behaves as `afterMetadata`
