# Progress readback

## ADDED Requirements

### Requirement: Stats are pure projections of immutable history
All statistics SHALL derive from `reviews` snapshots and current card state via
pure functions; no stat computation writes any row. Renames and deletions SHALL
NOT change historical numbers (snapshots rule). The stats surface is hidden by
default behind a Settings toggle.

#### Scenario: Delete-proof history
- **WHEN** the most-reviewed move is deleted and stats recompute
- **THEN** the calendar, distributions, and top-5 keep counting it under its snapshot name

### Requirement: Calendar heat-map with drilldown
The stats surface SHALL render one year of daily review counts as a heat-map;
selecting a day drills into that day's reviews with per-move detail (snapshot
name, category, rating). Streak SHALL count consecutive days with ≥1 review
ending today.

#### Scenario: Day counts match the ledger
- **WHEN** heat-map values are compared against a direct query over `reviews` grouped by local day
- **THEN** every day matches exactly, including empty days

### Requirement: Aura fingerprint
Users SHALL link move pairs with a directed affinity (`natural | possible |
stretch`) and notes; presets are saveable with exactly one default. Aura data
SHALL feed transition indicators in set-building and edges in the discovery
graph, and SHALL never alter atoms.

#### Scenario: One default preset
- **WHEN** a second preset is marked default
- **THEN** the previous default is unmarked in the same transaction

### Requirement: Labs workspace
Labs SHALL organize longitudinal work: kanban statuses idea → attempting →
landed → clean, linked moves, quicklog entries (text + optional video
reference), and milestones with completion stamps. Labs reference atoms and
never own them — deleting a lab leaves every referenced entity intact.

#### Scenario: Lab deletion is shallow
- **WHEN** a lab with linked moves and milestones is deleted
- **THEN** the moves, their media, and their review history are untouched

### Requirement: Full JSON backup round-trip
Export SHALL produce one JSON document covering all entities and preferences
(media as pointers + hashes, never bytes). Import SHALL offer Replace-All and
Merge (LWW on `updatedAt`); Clear Data SHALL auto-export a backup first.

#### Scenario: Replace-all fidelity
- **WHEN** a library is exported, the store wiped, and the file imported Replace-All
- **THEN** every table and preference matches the original field-for-field
