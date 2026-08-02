# Review loop & scheduling

## ADDED Requirements

### Requirement: FSRS parity by golden vectors
The Kotlin FSRS engine SHALL reproduce the ancestor's `fsrs 2.0.1` scheduling
exactly: given identical card state, settings, rating, and clock, the resulting
stability, difficulty, state, and due instant match the golden vectors. The
parity suite is a hard gate; a deviation is a stop-the-line defect, never a
tolerance.

#### Scenario: Vector replay
- **WHEN** every golden vector is replayed under an injected clock
- **THEN** all outputs match byte-for-byte after canonical serialization

### Requirement: Scheduling settings are global and non-destructive
The engine SHALL expose desired retention, maximum interval, fuzzing, and
learning/relearning steps as user-editable global settings with ancestor defaults (0.85, 36500d, on, [10m], [10m])
and clamps (retention ∈ [0.70, 0.97]; max interval ≥ 1d; steps non-negative).
Editing SHALL write preferences only — no card mutation, no reschedule; new
parameters apply at each card's next natural review. Reset-to-defaults exists.

#### Scenario: Edit touches no cards
- **WHEN** retention changes from 0.85 to 0.90
- **THEN** zero `fsrs_cards` rows change, and the next review of any card uses 0.90

### Requirement: Launchers count due-now honestly
The state-based launcher SHALL count due-now cards grouped by visible learning
state; an entity with no card SHALL count and launch as New. Deck launchers
SHALL apply smart criteria or manual membership plus optional sessionSize.

#### Scenario: Cardless move is drillable
- **WHEN** a move has never been reviewed
- **THEN** it appears in the New count and a session including it can start

### Requirement: Reveal-first single-card session
An active session SHALL show one centered card, media-first, with rating
controls hidden until reveal; no swipe-preview of upcoming cards. The committed
FSRS result SHALL drive the entity's persisted visible state (graduating into
FSRS Review state maps to the strongest visible state). Session refresh SHALL
preserve the current card; only the primary visible surface plays media.

#### Scenario: Commit drives state
- **WHEN** a GOOD rating graduates a card into FSRS Review state
- **THEN** the entity's stored visible state becomes the mastery label and the library reflects it reactively

#### Scenario: Refresh keeps position
- **WHEN** the due set changes mid-session (e.g. sync applies inbound events)
- **THEN** the current card remains displayed and the queue updates behind it

### Requirement: Party mode
Party mode SHALL implement idle → cycling → revealing → revealed: shake starts
an accelerating flip through candidates (60ms → 260ms), settling on a random
entity; move and combo variants exist. Fresh installs default to Party; the
review tab routes by AppMode. Party reveals SHALL NOT write review events.

#### Scenario: Party writes nothing
- **WHEN** ten party reveals occur
- **THEN** the review ledger and all FSRS cards are unchanged

### Requirement: Battle mode
Battle SHALL run timed sessions (Easy 90s / Medium 60s / Hard 30s) through
intro → active → results, tracking score, streak, longest streak, and rating
counts, persisting one battle_results row per session. Battle ratings SHALL
append review events like normal reviews.

#### Scenario: Session persists once
- **WHEN** a Hard battle ends
- **THEN** exactly one result row exists with its counts, and each rated move produced one review event
