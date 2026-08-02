# Arsenal

## ADDED Requirements

### Requirement: Three view modes, persisted
The library SHALL offer exactly three view modes cycling Glance → Scan → Study,
persisted per surface across restarts. Glance is media-first gallery; Scan is a
dense text list; Study shows rich cards with inline playback and full metadata.

#### Scenario: Cycle and persist
- **WHEN** the user cycles from Glance twice and relaunches the app
- **THEN** the library opens in Study mode

### Requirement: Category and time organization
The library SHALL group by user categories (arbitrary ARGB colors) and by
creation month with date lines; search and filters SHALL compose. An empty
category or filter result renders an explanatory empty state, never a blank.

#### Scenario: Filter composition
- **WHEN** a category filter and a search term are both active
- **THEN** results satisfy both, and clearing either restores the other's results

### Requirement: Detail surfaces are honest about state
Move and combo detail SHALL render current store state reactively: FSRS state
label, media metadata line (source filename + managed filename), notes, journal
(combo), and status tag. Media that cannot be resolved SHALL render a ghost
placeholder with the reason — never a fake thumbnail or a crash.

#### Scenario: Missing media is a ghost
- **WHEN** a move's video cannot be resolved locally
- **THEN** the detail shows a ghost placeholder naming the state (e.g. "on iCloud — tap to download") and every non-media action still works

### Requirement: Combo journal surface
Combo detail SHALL render the append-only journal chronologically with kind
badges and video references, plus a jot box appending `jot` entries. Status
changes from the tag control append their `status` rows via the store rule.

#### Scenario: Jot lands as ledger
- **WHEN** the user types a jot and confirms
- **THEN** exactly one journal row appears, the box clears, and a plan dated today (if any) is stamped complete

### Requirement: Recently Deleted with two-key restore
A Recently Deleted surface SHALL list archived and inbound-tombstoned items,
offering restore and permanent-delete. Permanent delete SHALL require explicit
confirmation and follow media deletion rules (owned by `media`).

#### Scenario: Restore round-trip
- **WHEN** an archived move is restored
- **THEN** it reappears in library and drill surfaces with FSRS card, reviews, and media intact
