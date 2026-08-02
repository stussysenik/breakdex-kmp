# Proposal: graph

> **Depends on: `store`, `progress` (aura). M5.**

## Why
The graph is where "organize in graph context" pays off: the library becomes a
navigable network of moves, combos, decks, and notes, surfacing transitions the
user has and — more valuably — the combinations they have never tried. Strictly
read-only until an insight is promoted through an existing guarded flow.

## What Changes
- **Projection (pure)** — deterministic `{nodes, edges}` over moves, combos,
  comboMoves, decks, deckMoves, aura_links, notes, plans. Node kinds
  `move | combo | note | plan | deck`; edge kinds `combo-sequence` (adjacency
  in combos), `aura-affinity`, `deck-membership`, `annotation`. Degrades
  gracefully when optional relations are absent.
- **View** — interactive force-directed diagram: kind filters, focus mode
  revealing a node's neighborhood, click-through to detail surfaces, category
  clusters, persistent inspector with connection counts, legend, explanatory
  empty state.
- **Combination discovery** — candidate pairs with an `aura-affinity` edge but
  no `combo-sequence`; co-occurrence fallback when affinity is absent;
  already-combined pairs excluded; orphan nodes listed; each candidate
  promotable into the real combo-creation flow seeded with the pair.
- **Spatial canvas** — freeform drag positioning; saved named layouts stored
  additively (reference ids, never mutate entities); layout deletion leaves
  entities intact; ghost placeholder + prune action for deleted entities.

## Dependencies
- Combo-creation flow (`capture`) as the promotion target.

## Non-goals
- No graph editing of atoms — read-only until promotion.
- No layout algorithms beyond one force-directed default; no 3D.

## Success criteria
- Determinism gate: identical store state → identical projection (order-stable
  ids), property-tested.
- Discovery correctness on a seeded fixture: candidates, exclusions, fallback,
  and orphans each asserted exactly.
- Promotion produces a normal combo indistinguishable from a hand-made one.
