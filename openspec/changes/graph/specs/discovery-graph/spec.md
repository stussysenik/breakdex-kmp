# Discovery graph

## ADDED Requirements

### Requirement: Pure deterministic projection
The graph projection SHALL be a pure function of store state returning
`{nodes, edges}` with stable ordering: node kinds `move | combo | note | plan |
deck`; edge kinds `combo-sequence | aura-affinity | deck-membership |
annotation`. Missing optional relations SHALL yield a smaller graph, never a
failure.

#### Scenario: Determinism
- **WHEN** the projection runs twice on the same store snapshot
- **THEN** outputs are identical, including ordering

### Requirement: Read-only interactive view
The graph view SHALL support kind filters, node focus (neighborhood reveal),
category clustering, an inspector with connection counts, a legend, and
click-through to existing detail surfaces. No interaction in the view SHALL
mutate any entity.

#### Scenario: Focus reveals neighborhood
- **WHEN** a move node is focused
- **THEN** its direct edges and neighbors render emphasized and the inspector shows its counts, with the full graph reachable by unfocusing

### Requirement: Combination discovery
Discovery SHALL list pairs with an aura-affinity edge but no combo-sequence
edge, excluding already-combined pairs; when no affinity data exists it SHALL
fall back to co-occurrence (shared combos/decks); orphan nodes (no edges) are
listed separately. Selecting a candidate SHALL open the guarded combo-creation
flow seeded with the pair — discovery itself writes nothing.

#### Scenario: Candidate set exact
- **WHEN** the seeded fixture (affinity A–B, combo containing B–C, orphan D) is projected
- **THEN** candidates = {A–B}, B–C is excluded, and D is listed as orphan

#### Scenario: Promotion is ordinary creation
- **WHEN** candidate A–B is promoted and saved
- **THEN** the resulting combo is a normal `idea` combo with steps [A, B] and discovery re-lists without the pair

### Requirement: Spatial canvas layouts are additive
Named layouts SHALL store only node positions keyed by entity id, created and
deleted without touching entities. A layout entry whose entity was deleted
SHALL render as a ghost placeholder with a prune action.

#### Scenario: Layout outlives entity
- **WHEN** a move in a saved layout is deleted and the layout opens
- **THEN** a ghost renders at its position, pruning removes only the layout entry, and no other layout node moved
