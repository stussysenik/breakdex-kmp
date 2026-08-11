# Discovery graph

## ADDED Requirements

### Requirement: Graph is a closed-algebraic, deterministic projection
The graph SHALL be a pure function of store state returning a `FlowGraphData`
value with parallel `nodes` and `edges` lists and **stable ordering** (sorted by
node id, then edge id) so two projections of the same snapshot are identical,
including order. Node and edge kinds are closed algebraic types — no subclass
outside the sealed hierarchy is a valid graph element.

#### Node kinds (sealed `GraphNode`)
- `MoveNode(id: MoveId, label, category, mastery: MasteryTier, fsrsState: Int?)`
- `ComboNode(id: ComboId, label, stepCount: Int)`
- `NoteNode(id: NoteId, excerpt: String)`
- `PlanNode(id: PlanId, label, completed: Boolean)`
- `DeckNode(id: DeckId, label, memberCount: Int)`

All IDs are value classes over UUID strings (`MoveId`, `ComboId`, `NoteId`,
`PlanId`, `DeckId`, `NodeId`). `MasteryTier` is `New | Learning | Mastered`,
derived from FSRS state: no card → New; FSRS New/Learning/Relearning → Learning;
FSRS Review → Mastered.

#### Edge kinds (sealed `GraphEdge`)
- `ComboSequenceEdge(from, to, sequenceIndex)` — ordered adjacency within a combo.
- `AuraAffinityEdge(from, to, affinity)` — directed; `affinity` is
  `Natural | Possible | Stretch`, ordered by pull strength (Natural strongest).
- `DeckMembershipEdge(deckId, memberId)` — entity belongs to a deck.
- `AnnotationEdge(noteId, targetId)` — note/plan attached to a node.

Missing optional relations SHALL yield a smaller graph, never a failure; an
empty store yields `FlowGraphData.empty`.

#### Scenario: Determinism
- **WHEN** the projection runs twice on the same store snapshot
- **THEN** the two `FlowGraphData` values are equal, including node and edge order

#### Scenario: Mastery tier mapping
- **WHEN** a move has FSRS state Relearning (3)
- **THEN** its `MoveNode.mastery` is `Learning`, not `Mastered`

### Requirement: Read-only interactive view
The graph view SHALL support the `FlowViewMode` machine — `map` (full graph),
`focus` (ego graph centered on the selected node, 1-hop neighbors only),
`clusters` (category-grouped) — plus `FlowFilter` (`all | moves | combos | sets`)
and a legend. Tapping a node selects it and opens an inspector; tapping a node
or its detail affordance navigates through to existing detail surfaces. **No**
interaction in the graph view SHALL mutate any entity, edge, or atom.

#### Scenario: Focus reveals neighborhood
- **WHEN** a move node is focused
- **THEN** only its direct edges and 1-hop neighbors render emphasized, the full
  graph is reachable by unfocusing, and the inspector shows its counts

#### Scenario: Filter narrows nodes
- **WHEN** `FlowFilter.moves` is active
- **THEN** only `MoveNode`s render; combo/set/note/plan/deck nodes and edges that
  touch them are hidden

### Requirement: Inspector reports connection profile
Selecting a node SHALL populate a `SelectedNodeDetails` value: `node`,
`incomingCount`, `outgoingCount`, `neighborCount`, `reciprocalCount`
(bidirectional edges), `sameCategoryCount`, `crossCategoryCount`, per-affinity
edge counts (`natural/possible/stretchTransitionCount`), and sorted
`neighborNames`. Counts are computed over the current (filtered) graph, so
filtering changes the inspector.

#### Scenario: Cross-category count is derived
- **WHEN** a node has 5 neighbors, 2 in its own category
- **THEN** `crossCategoryCount` is 3 and equals `neighborCount - sameCategoryCount`

### Requirement: Combination discovery with evidence-stamped explanations
Discovery SHALL list candidate pairs that have an `AuraAffinityEdge` but no
`ComboSequenceEdge`, excluding pairs already combined. Each candidate carries a
human-readable reason derived from its evidence:
- affinity edge → "You linked these as a <affinity> transition";
- co-occurrence fallback (shared combo or deck, when no affinity data) →
  "These appear together in <combo>/<deck>".

Orphan nodes (on no edge) are listed separately with the reason "No connections
yet". When no affinity data exists for the whole store, discovery SHALL fall
back to co-occurrence; when the store is empty it yields an empty candidate list
and empty orphan list. Selecting a candidate SHALL open the guarded
combo-creation flow seeded with the pair — discovery itself writes nothing.

#### Scenario: Candidate set exact
- **WHEN** the seeded fixture has affinity A–B, a combo containing B–C, and orphan D
- **THEN** candidates = {A–B}, B–C is excluded (already combined), and D is listed as orphan

#### Scenario: Co-occurrence fallback
- **WHEN** no aura links exist but moves B and C share a deck
- **THEN** {B–C} appears as a candidate with the co-occurrence reason

#### Scenario: Promotion is ordinary creation
- **WHEN** candidate A–B is promoted and saved
- **THEN** the result is a normal `idea` combo with steps [A, B] and discovery
  re-lists without the pair

### Requirement: Isolated moves are surfaced, never dropped
Nodes on no edge SHALL always be discoverable: in `map`/`clusters` they render
at the canvas margin, and in discovery they appear in the orphan list. An
isolated node is never filtered out by the default `FlowFilter.all`, and
focusing it yields an empty neighborhood (inspector counts all zero).

#### Scenario: Isolated node is focusable
- **WHEN** the only move in the store has no edges and is focused
- **THEN** it renders alone with the inspector showing zero counts and the orphan
  reason

### Requirement: Spatial canvas layouts are additive
Named layouts SHALL store only node positions keyed by `NodeId` (x, y), created
and deleted without touching entities. Deleting a layout leaves every entity
intact. A layout entry whose entity was deleted SHALL render as a ghost
placeholder at its saved position with a prune action; pruning removes only the
layout entry and no other node moves.

#### Scenario: Layout outlives entity
- **WHEN** a move in a saved layout is deleted and the layout opens
- **THEN** a ghost renders at its position, pruning removes only the layout entry,
  and no other layout node moved
