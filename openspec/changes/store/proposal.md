# Proposal: store

> **Depends on: I1 (atom model, agreed), D3 (SQLDelight, proposed), `kernel`.
> M2, alongside `sync`.**

## Why
The local store is canonical on-device — the app must be fully functional with
no account, forever. This change defines the complete domain model once, in
`commonMain`, as the SQLDelight schema plus sealed domain types, transcribed
from the ancestor's Drift schema so a synced account reads identically from
either client.

## What Changes
- **Domain atoms** — Move, Combo, ComboMove (ordered join), Set + SetItem
  (polymorphic over move|combo|set), with `count` beat metadata, categories,
  learning states, archive vs tombstone distinction.
- **Review domain** — FsrsCard (polymorphic {entityId, entityType}), Review with
  immutable display snapshot, Deck (smart JSON criteria | manual) + DeckMove,
  BattleResult.
- **Notes & planning** — MoveNoteEntry; ComboNoteEntry as the append-only combo
  journal (kinds jot|status|plan|duplicate, video by reference); ComboPlan
  (intentions, evidence-stamped completion).
- **Progress domain** — Lab + LabMove + LabEntry + Milestone, Achievement
  (botanical tiers, forward-only), AuraLink + AuraPreset.
- **Media & durability tables** — AssetManifest (PK contentHash), AssetCopy,
  SyncProvider, SyncOperation, SyncLog, ProvenanceEvent (explanatory, never
  authoritative).
- **Preference-backed objects** — Category, CustomLearningState, FsrsSettings,
  AppMode, view-mode and personalization settings via a common `Prefs` seam.
- **Reactivity** — every read surface is a cold Flow from SQLDelight queries;
  screens observe, never poll.

## Dependencies
- `contract` payload schemas — column set must serialize losslessly to sync.v1.
- `kernel` — clock, failure algebra, canonical JSON.

## Non-goals
- No sync engine (the `sync` change) — this change only marks dirtiness in
  SyncLog on write.
- No migration importer from the Flutter app's SQLite file; a synced account is
  the migration path (D7 co-existence). Revisit only if the user asks.
- No media byte handling (the `media` change).

## Success criteria
- Schema round-trip gate: every entity encodes to its sync.v1 payload and back
  losslessly (field-for-field against contract fixtures).
- The cross-client identity test: a fixture library pulled via sync.v1 produces
  row counts and field values identical to the ancestor's expected dataset.
- All invariants below hold under a property test (e.g. journal append-only,
  achievement tiers never regress).
