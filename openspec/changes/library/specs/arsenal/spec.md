# Arsenal

## ADDED Requirements

### Requirement: Three view modes, persisted
The library SHALL offer exactly three view modes cycling `Glance → Scan → Study`,
persisted per surface across restarts under `arsenal_view_mode`. `Glance` is a
media-first 2-column gallery; `Scan` is a dense text list; `Study` shows rich
cards with inline playback and full metadata. The declaration order IS the cycle
order. Stored values migrate legacy names (`grid`→glance, `list`→scan) on first
read and unknown/absent values default to `Glance`.

#### Scenario: Cycle and persist
- **WHEN** the user cycles from Glance twice and relaunches the app
- **THEN** the library opens in Study mode

#### Scenario: Legacy migration
- **WHEN** a stored value of `grid` is read
- **THEN** it resolves to Glance and is re-persisted as `glance`

### Requirement: Segment toggle (moves / combos)
The library SHALL segment its feed into `Moves` and `Combos`, toggled by a pill
control. The active segment is transient UI state (not persisted). The search
query and sort are **global across segments** — switching segments never silently
re-orders or re-filters the list.

#### Scenario: Segment switch keeps sort
- **WHEN** the user is on Moves sorted by Recently Practiced and switches to Combos
- **THEN** Combos render under the same Recently Practiced sort

### Requirement: Search is debounced and composable
Search SHALL filter by name substring, case-insensitive, with a 300ms debounce so
a keystroke burst applies once. The query composes with the active sort and
segment: results are the segment's rows matching the query, ordered by the sort.
Clearing the query restores the unfiltered, sorted segment.

#### Scenario: Query narrows then clears
- **WHEN** the user types "wind" and later clears the field
- **THEN** only matching moves show while typing, and the full sorted list returns on clear

### Requirement: Sorting with total fallback chains
The library SHALL sort by `LibrarySort { recentlyAdded, recentlyFilmed,
recentlyPracticed, alphabetical }`, persisted under `library_sort`, default
`recentlyAdded`. Each resolves an `effectiveDate` through a fallback chain that
always terminates at `createdAt` (a non-nullable column), so no entity falls out
of the ordering:
- moves: added→`createdAt`, filmed→`videoCreationDate ?? createdAt`,
  practiced→`updatedAt ?? createdAt`, alphabetical→`createdAt` (date caption
  stands in).
- combos: filmed falls back to `createdAt` (a combo has no capture date) and the
  combo tab discloses this fallback with a notice rather than faking it.

Date sorts run newest-first; A–Z runs name-first; both break ties by name then id
for deterministic order. The resolved date dimension (`added | filmed |
practiced`) is reported separately from the active sort so a caption never
labels an added-date value "Filmed".

#### Scenario: Unfilmed move under filmed sort
- **WHEN** a move with no video is sorted by Recently Filmed
- **THEN** it orders by its added date and its date line reports "added", not "filmed"

### Requirement: Month grouping is a projection of date sorts
The library SHALL group items by creation month with date lines **only** when the
active sort is a date dimension and the view mode is not `Study` (a Study card
fills the viewport — a header between cards is scroll noise with no scanning
benefit). A–Z and Study never group. Month labels read relatively for the near
past ("This month", "Last month") and absolutely otherwise ("June 2026").

#### Scenario: A–Z does not group
- **WHEN** the sort is alphabetical
- **THEN** no month headers render, regardless of view mode

### Requirement: Empty, loading, and error states are explicit
An empty feed renders an explanatory empty state — "No results" when a search
query is active, else "No moves yet" / "No combos yet" with a "Tap + …" call to
action — never a blank. Loading shows an indeterminate loader; an error shows a
message naming the failure. These states are mutually exclusive and one is
always present.

#### Scenario: Empty query vs empty search
- **WHEN** the store has no moves
- **THEN** the empty state reads "No moves yet"; if instead a search matches
  nothing it reads "No results"

### Requirement: Detail surfaces are honest about state
Move and combo detail SHALL render current store state reactively: FSRS state
label, media metadata line (source filename + managed filename), notes, journal
(combo), and status tag. Media that cannot be resolved SHALL render a ghost
placeholder naming the state (e.g. "on iCloud — tap to download") — never a fake
thumbnail or a crash — and every non-media action still works.

#### Scenario: Missing media is a ghost
- **WHEN** a move's video cannot be resolved locally
- **THEN** the detail shows the ghost placeholder and every non-media action still works

### Requirement: Combo journal surface
Combo detail SHALL render the append-only journal chronologically with kind
badges and video references, plus a jot box appending `jot` entries. Status
changes from the tag control append their `status` rows via the store rule.

#### Scenario: Jot lands as ledger
- **WHEN** the user types a jot and confirms
- **THEN** exactly one journal row appears, the box clears, and a plan dated today
  (if any) is stamped complete

### Requirement: Recently Deleted with two-key restore
A Recently Deleted surface SHALL list archived and inbound-tombstoned items,
offering restore and permanent-delete. Permanent delete SHALL require explicit
confirmation and follow media deletion rules (media are owned by `media`).
Restore clears `archivedAt` only, leaving tombstones and history intact.

#### Scenario: Restore round-trip
- **WHEN** an archived move is restored
- **THEN** it reappears in library and drill surfaces with FSRS card, reviews, and media intact
