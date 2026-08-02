# Proposal: progress

> **Depends on: `store`, `drill`. M5.**

## Why
Reading back performance closes the practice loop: honest stats over the
immutable review history, botanical achievements for long arcs, and the aura
fingerprint that feeds the graph and set-building. All of it is derived, pure
projection over the store — nothing here writes atoms.

## What Changes
- **Stats** — counts by learning state, rating distribution, timeline history,
  retention curves, one-year calendar heat-map with per-day drilldown (per-move
  detail), top-5 most-reviewed (enriched), due summary, streak; plain-text
  Stats Summary export. Stats surface hidden by default, toggled in Settings.
- **Achievements** — the botanical garden (seed/sprouting/growing/mastered per
  store rules) with garden and tile surfaces; recomputation job on review
  commit; forward-only enforcement already in `store`.
- **Aura** — affinity links (natural | possible | stretch, notes) between
  moves, directed; aura presets (one default); link tiles and transition
  indicators consumed by library, graph, and set-building surfaces.
- **Labs** — project workspace over sets/moves: lab list/board (kanban idea →
  attempting → landed → clean), timeline, quicklog entries, milestones.
- **Export/backup surfaces** — Export Full JSON Backup, Import JSON (Replace-
  All | Merge), Clear Data with automatic pre-backup — all over store codecs.

## Dependencies
- Snapshot-immutable reviews (`store`) make every stat rename/delete-proof.

## Non-goals
- No server-side analytics; all projections compute locally.
- No social/leaderboard anything.

## Success criteria
- Every stat is a pure function of store state: property test — recomputing on
  a copied store yields identical numbers; deleting a reviewed entity changes
  no historical stat.
- JSON backup round-trip: export → wipe → import(Replace-All) reproduces a
  field-identical store (media pointers included, bytes untouched).
- Heat-map day counts match a SQL oracle over `reviews` for a 1k-review fixture.
