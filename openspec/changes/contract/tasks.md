# Tasks: contract (M1)

One step → verify with its own gate → next. Never commit or stage. Ambiguity →
`NOTES.md`, stop. Discrepancies between codecs, live rows, and docs are findings
for NOTES.md — the live deployment is truth.

## 1. Transcribe

- [ ] 1.1 Export the ancestor codec shapes (`*_codec.dart`) into
      `protocol/sync.v1.md` payload schemas (JSON Schema per entity type).
      Test: every schema names every field the codec writes; none it doesn't.
- [ ] 1.2 Document envelope, LWW, tombstone, cursor, and function contracts in
      the same file. Test: doc answers every scenario in the spec without
      referencing Flutter source.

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
