# Proposal: library

> **Depends on: I1 (agreed), `store`. M3. Parity baseline: ancestor Arsenal.**

## Why
The Arsenal is the home surface — every atom is found, browsed, and opened here.
It must be visual-first (chrome communicates through media and anchors; text is
for input and settings) and fast under a large video library.

## What Changes
- **Arsenal machine + screens** — moves and combos libraries with three view
  modes cycling **Glance** (large media-first gallery) → **Scan** (dense list) →
  **Study** (rich cards, inline playback, full metadata), persisted per surface.
- **Organization** — category browsing (user categories with arbitrary color),
  search, filters, month-grouped date lines, library sort.
- **Detail surfaces** — move detail (player, metadata line with source + managed
  filenames, notes, FSRS state, aura links, provenance trail) and combo detail
  (title · transition chain · status tag · player + step line · journal · jot
  box; Plan / Duplicate / Edit / Share / Delete behind an overflow menu).
- **Sets** — set list and detail composing moves/combos/sets; creation and
  ordering.
- **Recently Deleted** — archived and tombstoned items with restore /
  permanent-delete, per store semantics.
- **Personalization hooks** — global label renames (page title, Moves/Combos
  nouns) and custom learning-state labels render everywhere from Prefs.

## Dependencies
- `media` for playback surfaces (single-playing-surface coordinator); until it
  lands, detail screens render thumbnails with an honest placeholder player.

## Non-goals
- No creation flows (the `capture` change), no drill surfaces (`drill`), no
  graph views (`graph`).
- No collaborative or shared libraries.

## Success criteria
- View-mode cycling, persistence, and month grouping proven by machine tests.
- A 500-move fixture library scrolls without dropped frames on a mid-tier
  Android device (measured, shell-stage gate).
- Rename/archive/restore flows leave stats and media intact (store scenarios
  re-verified through the UI machines).
