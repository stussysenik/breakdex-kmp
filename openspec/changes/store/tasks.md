# Tasks: store (M2)

One step → compile → run its test → next. Never commit or stage. Ambiguity →
`NOTES.md`, stop. The ancestor Drift schema is the transcription source; the
contract fixtures are the correctness oracle.

## 1. Schema
- [ ] 1.1 SQLDelight tables for atoms (moves, combos, combo_moves, sets,
      set_items). Test: order/count round-trip + set-cycle rejection.
- [ ] 1.2 Review tables (fsrs_cards, reviews, decks, deck_moves,
      battle_results). Test: snapshot immutability under rename/delete.
- [ ] 1.3 Notes/planning (move_note_entries, combo_note_entries, combo_plans).
      Test: journal append-only property test; status auto-append.
- [ ] 1.4 Progress (labs, lab_moves, lab_entries, milestones, achievements,
      aura_links, aura_presets). Test: forward-only tier property test.
- [ ] 1.5 Media/durability (asset_manifest, asset_copies, sync_providers,
      sync_operations, sync_log, provenance_events). Test: manifest PK is
      contentHash; copyCount semantics stored.

## 2. Domain layer
- [ ] 2.1 Sealed domain types + mappers over the schema; Flow-based queries per
      read surface. Test: library Flow emits on write.
- [ ] 2.2 sync.v1 codecs: entity ⇄ payload. Test: lossless round-trip against
      every contract fixture.
- [ ] 2.3 `Prefs` seam + typed settings objects with ancestor defaults.
      Test: fresh-install defaults scenario.

## 3. Gate
- [ ] 3.1 `verify_store.sh`: schema tests, fixture round-trip, property tests,
      drivers compile on android/native/wasm. Print `NOT PROVEN:` for OPFS
      persistence until `shell` lands. Test: red/green on seeded codec drift.
