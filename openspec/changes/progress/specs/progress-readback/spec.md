# Progress readback

## ADDED Requirements

### Requirement: Stats are pure projections of immutable history
All statistics SHALL derive from `reviews` snapshots and current FSRS card state
via pure functions; no stat computation writes any row. Renames and deletions
SHALL NOT change historical numbers (the snapshot rule). The stats surface is
hidden by default behind a Settings toggle. Every stat recomputes identically on
a copied store, and deleting a reviewed entity changes no historical stat.

#### Scenario: Delete-proof history
- **WHEN** the most-reviewed move is deleted and stats recompute
- **THEN** the calendar, distributions, and top-5 keep counting it under its snapshot name

#### Scenario: Purity
- **WHEN** the stats projection runs on two deep copies of the same store
- **THEN** every number is identical

### Requirement: Calendar heat-map with drilldown
The stats surface SHALL render one year of daily review counts as a heat-map;
selecting a day drills into that day's reviews with per-move detail (snapshot
name, category, rating, FSRS pre/post state). The heat-map MUST derive from
`dailyCounts` over the trailing 365 days; a day with no reviews renders as the
coolest tier, not as absent.

#### Scenario: Day counts match the ledger
- **WHEN** heat-map values are compared against a direct query over `reviews` grouped by local day
- **THEN** every day matches exactly, including empty days

### Requirement: Streak counts consecutive active days
The streak SHALL be the count of consecutive days with at least one review,
ending today or yesterday (a streak that ended two days ago reads 0). The
surface SHALL also expose a graduation streak: consecutive days where at least one
card graduated to FSRS Review state (`fsrsPreState != 2 AND fsrsPostState == 2`),
with the same today-or-yesterday rule.

#### Scenario: Streak breaks
- **WHEN** the user reviews Monday and Tuesday, skips Wednesday, reviews Thursday
- **THEN** the streak reads 1 (Thursday alone) after Wednesday's gap

#### Scenario: Streak anchored to today
- **WHEN** the last review was two days ago
- **THEN** the streak reads 0 even though a longer run precedes the gap

### Requirement: FSRS readback per move and in aggregate
The surface SHALL expose FSRS state for every entity: per-card state label
(`New | Practicing | Strong`, where FSRS New=0 / Learning+Relearning=1+3 map to
Practicing, Review=2 maps to Strong), stability, difficulty, due, reps, lapses.
Aggregates SHALL include `TotalStateCounts` (new/learning/review), `DueSummary`
(newDue / learningDue / reviewDue / totalDueToday / dueTomorrow), per-category
`CategoryMastery` (masteryPercent), and `overallRetention` — the mean
retrievability over cards with a last review.

#### Scenario: Retention denominator
- **WHEN** one card has a last review and one has never been reviewed
- **THEN** overallRetention averages only the reviewed card

### Requirement: Per-move card stats and review history
The surface SHALL list `CardReviewStats` per entity (display name, category, state
label, shown/again/hard/good/easy counts, successRatio, graduation flag, first/last
reviewed) and a chronological review timeline (`ReviewTimelineEntry`) with
snapshot name, category, rating, reviewedAt, and a graduation marker. Deleted
entities render under their snapshot name with a deleted marker.

#### Scenario: Graduation is flagged
- **WHEN** a review transitions a card from Learning to Review
- **THEN** that timeline entry's graduation flag is true

### Requirement: Due-progress grouping with buckets
Moves and combos SHALL be grouped into progress groups by category. Each move
carries a `ProgressDueBucket { now, today, tomorrow, later, unscheduled }`;
combo groups expose per-step buckets. Groups report `dueNowCount`,
`dueTodayCount`, `dueTomorrowCount`. A recommendation surfaces the best next
item: ranked by due-bucket priority (now > today > tomorrow > later >
unscheduled), then review count (desc), then most-recently-reviewed, and states
a reason ("Best next move", "Up today", "Coming tomorrow", "Stable for now",
"Still unstarted").

#### Scenario: Recommendation picks the most urgent
- **WHEN** one move is due now and three are due later
- **THEN** the recommendation names the move due now with reason "Best next move"

### Requirement: Empty, loading, and error states are explicit
With no reviews yet, the stats surface SHALL render zeroed rows and an
empty-state explanation ("No reviews yet — your stats appear here"), not a blank
or a broken chart. Loading shows a loader; an error names the failure. The
surface is reachable only when the Settings toggle is on; while off it is hidden.

#### Scenario: First launch
- **WHEN** a user opens stats before any review exists
- **THEN** the heat-map is fully cool, aggregates read 0, and the empty-state copy shows

### Requirement: Aura fingerprint
Users SHALL link move pairs with a directed affinity (`natural | possible |
stretch`) and notes; the link is stored as `AuraLink(fromMoveId, toMoveId,
affinity, notes)`. Presets are savable with exactly one default — marking a
second preset default unmarks the previous one in the same transaction. Aura
data SHALL feed transition indicators in set-building and `AuraAffinityEdge`s in
the discovery graph, and SHALL never alter atoms.

#### Scenario: One default preset
- **WHEN** a second preset is marked default
- **THEN** the previous default is unmarked in the same transaction

### Requirement: Labs workspace
Labs SHALL organize longitudinal work: kanban statuses `idea → attempting →
landed → clean`, linked moves, quicklog entries (text + optional video
reference), and milestones with completion stamps. Labs reference atoms and
never own them — deleting a lab leaves every referenced entity, its media, and
its review history intact.

#### Scenario: Lab deletion is shallow
- **WHEN** a lab with linked moves and milestones is deleted
- **THEN** the moves, their media, and their review history are untouched

### Requirement: Full JSON backup round-trip
Export SHALL produce one JSON document covering all entities and preferences
(media as pointers + hashes, never bytes). Import SHALL offer Replace-All and
Merge (LWW on `updatedAt`); Clear Data SHALL auto-export a backup first. All
three operate over store codecs.

#### Scenario: Replace-all fidelity
- **WHEN** a library is exported, the store wiped, and the file imported Replace-All
- **THEN** every table and preference matches the original field-for-field
