# Tasks: contract (M1)

One step → verify with its own gate → next. Never commit or stage. Ambiguity →
`NOTES.md`, stop. Discrepancies between codecs, live rows, and docs are findings
for NOTES.md — the live deployment is truth.

## 1. Transcribe

- [x] 1.1 Export the ancestor codec shapes (`*_codec.dart`) into
      `protocol/sync.v1.md` payload schemas (JSON Schema per entity type).
      Test: every schema names every field the codec writes; none it doesn't.
      **Verified** — `protocol/sync.v1.md` carries the envelope definition and
      all 10 entity payload schemas (move 17, combo 6, comboMove 4, deck 5,
      deckMove 2, moveNoteEntry 3, comboNoteEntry 6, reviewEvent 3, fsrsCard 7,
      tombstone 3 fields). Each schema's keys were mechanically extracted from
      its codec's `*ToSyncJson` / json-block and compared: every field the codec
      writes is named, none invented. Three spec-vs-codec discrepancies found and
      filed in `openspec/changes/contract/NOTES.md` (not papered over): F1
      envelope wire encoding (ms-epoch int `updatedAt`, payload nests at `json`,
      no per-record `userId`, identity `localId`); F2 reviewEvent `rating` is the
      integer index 0–3, not the string enum the spec writes; tombstone carries
      `{id, deletedAt, clientOpId}` with `entityType` contextual (not a payload
      field) per the live `_tombstoneArg`. The payload schemas follow the codecs
      (live truth, D4); the envelope representation is reconciled in 1.2.
- [x] 1.2 Document envelope, LWW, tombstone, cursor, and function contracts in
      the same file. Test: doc answers every scenario in the spec without
      referencing Flutter source.
      **Verified** — `protocol/sync.v1.md` now carries: the wire envelope
      (descriptive record, tombstone, reviewEvent) with the logical↔wire field
      mapping (`localId`≡`id`, `json`≡`payload`, ms-epoch `updatedAt`, `userId`
      implicit); the 10 entity payload schemas; the function contracts
      (`sync-push`, `sync-pull`, `reviews-append`, and `fsrsCard` pull-only);
      record-level LWW; cursor-based delta pull; additive-only evolution; and
      the media-out-of-band rule. Checked all 11 spec scenarios are answered by
      the doc without referencing Flutter source (the `Source:` provenance
      annotations are not dependencies). Reconciled the NOTES.md F1/F2 findings
      into the doc: the envelope date format and field names now match the wire
      truth, and `reviewEvent.rating` is documented as the integer FSRS index.

## 2. Record fixtures

- [ ] 2.1 Record push/pull/realtime fixtures per entity type from the live
      deployment into `protocol/fixtures/sync.v1/`. Test: each fixture
      validates against its schema.
- [ ] 2.2 Record `appConfig`, `invites`, `entitlements` shapes (values redacted).
      Test: schemas validate the live rows.

## 3. Gate

- [ ] 3.1 Write `verify_contract.sh`: schema-validate all fixtures, check the
      closed entity-type set, print `NOT PROVEN:` for realtime-event fixtures if
      recorded from docs rather than the wire. Test: exits 0 on clean tree,
      non-zero when a fixture field is renamed.
