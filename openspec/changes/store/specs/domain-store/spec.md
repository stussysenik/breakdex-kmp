# Domain model & local store

## ADDED Requirements

### Requirement: Atom model is the schema's spine
The store SHALL model **move → combo → set** exactly: Combo composes ordered
Moves via ComboMove (`sequenceIndex`, per-step `count`); Set composes items of
type `move | combo | set` via SetItem (`position`), permitting sets-of-sets.
Beats (`count`, 1–16, default 4) are metadata on the atoms. All IDs are UUIDs;
every synced row carries `updatedAt` (LWW clock) and nullable `deletedAt`.

#### Scenario: Combo preserves order and counts
- **WHEN** a combo with steps [A(count 2), B(count 4), A(count 2)] is stored and re-read
- **THEN** the sequence, duplicate membership, and per-step counts read back identically

#### Scenario: Set of sets
- **WHEN** a set contains a move, a combo, and another set
- **THEN** all three resolve to their entities and cycles are rejected with a typed failure at insert

### Requirement: Archive and tombstone are independent hides
A Move SHALL carry both `deletedAt` (sync tombstone, inbound-driven) and
`archivedAt` + `archiveReason` (user-facing archive). Either alone SHALL hide
the move from library and drill surfaces; archived moves appear in Recently
Deleted with restore and permanent-delete actions. Restore clears `archivedAt`
only.

#### Scenario: Archive is not a delete
- **WHEN** a move is archived
- **THEN** no tombstone is emitted, its media and FSRS card persist, and it is restorable with full history

### Requirement: Review history is snapshot-immutable
Each Review row SHALL store `rating`, `reviewType`, `reviewedAt`, nullable
entity FKs (on-delete set-null), an immutable display snapshot
(`entityIdSnapshot`, `entityType`, `entityDisplayName`, `entityCategory`), and
`fsrsPreState`/`fsrsPostState`. Renaming or deleting an entity SHALL never
alter historical stats.

#### Scenario: Stats survive deletion
- **WHEN** a reviewed move is deleted and stats are recomputed
- **THEN** its reviews still appear under the snapshot name and category

### Requirement: FSRS cards are local projections of the ledger
The store SHALL permit FsrsCard rows (composite key `{entityId, entityType}`;
stability, difficulty, due, reps, lapses, fsrsState 0–3) to be written only by (a) the local FSRS
engine committing a review and (b) inbound sync of server-derived cards — which
SHALL win over any local value. An entity with no card SHALL read as New.

#### Scenario: Server derivation wins
- **WHEN** an inbound derived card differs from the locally computed card
- **THEN** the store keeps the server card and flags the divergence to diagnostics

### Requirement: Combo journal is append-only with evidence-stamped plans
The store SHALL keep ComboNoteEntry rows (kinds `jot | status | plan |
duplicate`; optional video reference as relative path + `videoHash`, never a
copy) append-only:
no update or user deletion of journal rows. Every Combo `status` change SHALL
auto-append a `status` row. ComboPlan rows are deletable/reorderable intentions;
`completedAt` SHALL be stamped only by evidence (a jot on `planDate`), never
required.

#### Scenario: Status change writes its own history
- **WHEN** a combo moves idea → attempting
- **THEN** the status field updates and exactly one immutable `status` journal row appears

### Requirement: Achievements are forward-only
Achievement tiers SHALL progress `seed → sprouting → growing → mastered`
(seed: exists; sprouting: ≥1 review; growing: ≥5 reviews with >60% GOOD/EASY;
mastered: FSRS Review state with stability > 7.0), may skip tiers, and SHALL
never regress even when the underlying metrics later fall.

#### Scenario: Metrics fall, tier holds
- **WHEN** a mastered move lapses and its stability drops below 7.0
- **THEN** the achievement remains `mastered`

### Requirement: Writes mark sync dirtiness, reads are reactive
Every mutation of a synced entity SHALL upsert a SyncLog row
(`{entityId, entityTable, action, changedAt, synced, videoSynced}`) in the same
transaction. All read surfaces SHALL be exposed as Flows that emit on relevant
table changes. ProvenanceEvent rows are appended for lifecycle events and SHALL
never be read to determine current state.

#### Scenario: Same-transaction dirtiness
- **WHEN** a move rename transaction commits
- **THEN** the SyncLog row for it exists with `synced = false`, and an open library Flow emits the new name without polling

### Requirement: Preferences are a typed common seam
The store SHALL keep categories (`{name, colorValue, isDefault}`, arbitrary
ARGB), custom learning states, FSRS settings, AppMode (`anki | party`, fresh installs default `party`),
view modes, and personalization labels SHALL live behind one typed `Prefs` seam
(platform-appropriate storage), not in the DB — mirroring the ancestor so no
schema divergence arises.

#### Scenario: Fresh install defaults
- **WHEN** the app first launches on a clean device
- **THEN** AppMode is `party`, FSRS settings equal ancestor defaults (retention 0.85, steps [10m], max interval 36500d, fuzz on), and no stored preference is ever overridden by a later default change
