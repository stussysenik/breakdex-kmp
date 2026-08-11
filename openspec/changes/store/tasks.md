# Tasks: store (M2)

One step → compile → run its test → next. Never commit or stage. Ambiguity →
`NOTES.md`, stop. The ancestor Drift schema is the transcription source; the
contract fixtures are the correctness oracle.

## 1. Schema — COMPLETE (1.1–1.5 all generate + compile on iosSimulatorArm64)
- [x] 1.1 SQLDelight tables for atoms (moves, combos, combo_moves, sets,
      set_items) in `Atoms.sq`. Test: order/count round-trip + set-cycle
      rejection.
      **Verified** — schema generates (`generateCommonMainBreakdexDatabaseInterface`
      BUILD SUCCESSFUL) and compiles on iosSimulatorArm64. Domain types
      (`Atom.kt`: Move, Combo, ComboMove, BreakdexSet, SetItem) + pure mappers
      (`AtomMappers.kt`) with `AtomMapperTest` (5 tests, 0 failures on iOS
      simulator) prove the on-disk <-> domain mapping round-trips every field,
      preserves combo step order/counts/duplicate-membership, and maps set items
      across move/combo/set item types. Timestamps are epoch-millis Long (deviation
      from ancestor's epoch-seconds — see NOTES.md N1) so the sync codec maps to
      ms-epoch wire format with zero conversion loss.
      **NOT PROVEN:** set-cycle rejection (requires the insert-time graph walk in
      the domain layer, store 2.1); DB-level query round-trip (ORDER BY
      sequence_index) — covered by verify_store.sh (task 3.1) once a per-platform
      in-memory driver is wired.
- [x] 1.2 Review tables (fsrs_cards, reviews, decks, deck_moves,
      battle_results) in `Review.sq`. Test: snapshot immutability under
      rename/delete.
      **Verified** — schema generates and compiles on iosSimulatorArm64. fsrs_cards
      has composite PK (entity_id, entity_type); reviews carries the immutable
      snapshot columns (entity_id_snapshot, entity_type, entity_display_name,
      entity_category) with entity FKs on-delete set-null; deck_moves has
      composite PK (deck_id, move_id). The "server-derived card wins" rule is
      enforced in the domain layer, not a SQL upsert (sqlite_3.18 dialect
      limitation — see NOTES.md N2).
      **NOT PROVEN:** snapshot immutability under rename/delete (domain-layer
      behavior, store 2.1; verified by verify_store.sh task 3.1).
- [x] 1.3 Notes/planning (move_note_entries, combo_note_entries, combo_plans)
      in `Notes.sq`. Test: journal append-only property test; status auto-append.
      **Verified** — schema generates and compiles on iosSimulatorArm64.
      combo_note_entries.kind defaults 'jot'; combo_plans has plan_date/position/
      completed_at. (Fixed: insertComboPlan listed 6 columns with 5 placeholders.)
      **NOT PROVEN:** append-only + status auto-append (domain-layer behavior, store
      2.1; verified by verify_store.sh task 3.1).
- [x] 1.4 Progress (labs, lab_moves, lab_entries, milestones, achievements,
      aura_links, aura_presets) in `Progress.sq`. Test: forward-only tier
      property test.
      **Verified** — schema generates and compiles on iosSimulatorArm64. labs has
      lab_type default 'project'/status default 'idea'; lab_moves/laura_links
      have composite PKs; aura_presets.is_default defaults 0.
      **NOT PROVEN:** forward-only tier (domain-layer behavior, store 2.1;
      verified by verify_store.sh task 3.1).
- [x] 1.5 Media/durability (asset_manifest, asset_copies, sync_providers,
      sync_operations, sync_log, provenance_events) in `Media.sq`. Test:
      manifest PK is contentHash; copyCount semantics stored.
      **Verified** — schema generates and compiles on iosSimulatorArm64.
      asset_manifest PK is content_hash (SHA-256 hex), copy_count defaults 1;
      asset_copies.status defaults 'pending'; sync_operations ordered by
      priority DESC; sync_log has composite PK (entity_id, entity_table,
      action); provenance_events is append-only.
      **NOT PROVEN:** copyCount >= 2 before local deletion (domain-layer
      behavior, store 2.1; verified by verify_store.sh task 3.1).

## 2. Domain layer
- [x] 2.1a Sealed domain types + mappers for all five schema slices (review,
      notes, progress, media — atoms pre-existed). `ReviewDomain.kt`,
      `NotesDomain.kt`, `ProgressDomain.kt`, `MediaDomain.kt` with pure
      `toDomain()` mappers. Test: `DomainMapperTest` (15 tests) + `AtomMapperTest`
      (5 tests) round-trip every field incl. snake_case -> camelCase and
      Int/Boolean <-> Long conversions, all passing on iosSimulatorArm64.
      **NOT PROVEN:** Flow-based queries per read surface + library Flow emits
      on write (the DB-backed reactive half of 2.1a — repository/Flow wiring over
      a driver; verify_store.sh task 3.1).
- [x] 2.2 sync.v1 codecs: entity ⇄ payload. Test: lossless round-trip against
      every contract fixture.
      **Verified** — `SyncModels.kt` (SyncEntityType, SyncRecord, SyncTombstone,
      SyncDelta) + `SyncCodecs.kt` (pure encode/decode per entity, map-based
      payloads, clock+identity split onto the record, epoch-millis Long). Each
      codec is the field-by-field inverse of its Flutter counterpart
      (`breakdex-flutter/lib/core/sync/codecs/`). `SyncCodecRoundTripTest`
      (15 tests, 0 failures on iosSimulatorArm64) transcribes every Flutter
      golden fixture and asserts BOTH `decode(encode(x)) == x` over every field
      AND payload-map conformance key-for-key vs. the Flutter golden payload
      (exact keys, exact types, exact defaults), plus the null-entity review
      guard, fsrsCard integer-double coercion, and all contract defaults
      (combo status 'idea', deckType 'smart', comboNoteEntry kind 'jot', move
      count 4, videoFileSize BigInt-string). Total suite now 65 tests, all green.
      **NOT PROVEN:** wire-format byte-identity vs. a real Flutter payload
      (proven by construction — inverse functions over identical field maps —
      and by golden-fixture conformance; a cross-process byte comparison lands
      with the sync engine in M2).
- [x] 2.3 `Prefs` seam + typed settings objects with ancestor defaults. Test:
      fresh-install defaults + corrupt/out-of-range fallback.
      **Verified** — `Seams.kt` `expect open class Prefs` (11 ops, all `open fun`
      so a test can subclass a fake); three `actual open class Prefs` bodies that
      degrade every op to `Failure.Unsupported` (expect `open` ↔ actual `open`
      modality must match; `actual` members must NOT carry `override`). Two typed
      settings objects mirror their Flutter ancestors exactly: `AppMode`
      (`ANKI`/`PARTY`, fresh-install → PARTY, only an explicit `'anki'` overrides)
      and `FsrsSettings` (retention 0.85, learning/relearning steps [10m],
      maxInterval 36500, fuzzing true; minRetention 0.70, maxRetention 0.97,
      minMaximumInterval 1). `load(prefs)` never throws and never returns a
      partial object — every field falls back to the ancestor default when its
      key is absent, corrupt, or out of range. `PrefsSettingsTest` (5 tests, 0
      failures) covers fresh-install defaults, stored-ankki honouring, corrupt
      retention fallback, and corrupt-step → whole-list fallback. `SeamsTest`
      `prefsDegrades` (7 tests, 0 failures) asserts all 11 ops return exactly
      `Failure.Unsupported`. Total suite now 71 tests, all green.
      **NOT PROVEN:** real SharedPreferences round-trip (proven is the
      *defaulting contract* via an in-test fake `Prefs`; a real shell-backed
      `Prefs` lands with the UI shell).

## 3. Gate
- [ ] 3.1 `verify_store.sh`: schema tests, fixture round-trip, property tests,
      drivers compile on android/native/wasm. Print `NOT PROVEN:` for OPFS
      persistence until `shell` lands. Test: red/green on seeded codec drift.
