# sync.v1 — client-neutral backend protocol

## ADDED Requirements

### Requirement: Generic sync envelope
Every synced record SHALL be carried in the envelope
`{id: string(UUID), userId: string, updatedAt: ISO-8601 UTC string, clientOpId: string(UUID), payload: object}`.
`clientOpId` is the idempotency key: the backend applies an operation at most
once per `clientOpId`. `payload` is the entity's full JSON body per its schema —
partial patches are not part of v1.

#### Scenario: Duplicate push is a no-op
- **WHEN** the same upsert (same `clientOpId`) is pushed twice by any client
- **THEN** the stored row after the second push is byte-identical to the row after the first, and no second change event is emitted

#### Scenario: Envelope is client-agnostic
- **WHEN** a record written by the Flutter client and a record written by the KMP client are fetched for the same entity type
- **THEN** both validate against the same envelope + payload schema and carry no field identifying the writing client

### Requirement: Entity payload schemas are the closed set
v1 SHALL define exactly these synced entity types and their payload schemas,
transcribed from the ancestor codecs: `move`, `combo`, `comboMove`, `deck`,
`deckMove`, `moveNoteEntry`, `comboNoteEntry`, `reviewEvent`, `fsrsCard`,
`tombstone`. A payload field not named by the schema SHALL be preserved verbatim
by clients (unknown-field passthrough) and never invented.

#### Scenario: Unknown field passthrough
- **WHEN** a pulled `move` payload contains a field the client does not model
- **THEN** a later push of that record from that client still carries the field unchanged

#### Scenario: Media stays out of band
- **WHEN** any payload is validated
- **THEN** it contains no video bytes and no base64 media — only relative paths, provider pointers (Drive file id / object key), and `contentHash`

### Requirement: Record-level LWW with tombstones
Conflict resolution SHALL be last-writer-wins at record granularity, keyed on
`updatedAt`, with deletes propagated exclusively as `tombstone` records
(`{id, entityType, deletedAt, clientOpId}`). A hard delete SHALL never cross the
protocol. A tombstone SHALL win over any upsert with an earlier `updatedAt` and
lose to a later one (undelete by re-upsert).

#### Scenario: Cross-client conflict
- **WHEN** the Flutter client and the KMP client both edit the same move offline and later sync, Flutter's `updatedAt` being later
- **THEN** both clients converge on Flutter's payload and no field-merged hybrid exists anywhere

#### Scenario: Delete then late edit
- **WHEN** client A deletes a combo (tombstone at T2) and client B pushes an edit with `updatedAt` T1 < T2
- **THEN** the combo remains deleted on both clients after both sync

### Requirement: Append-only review ledger
Every client SHALL treat `reviewEvent` records
(`{id, entityId, entityType: move|combo, rating: AGAIN|HARD|GOOD|EASY, reviewedAt, clientOpId}`)
as append-only, written via `reviews-append`: never updated,
never tombstoned, never re-ordered. The ledger is the sole input to FSRS card
derivation.

#### Scenario: Interleaved reviews from two clients
- **WHEN** the same move is reviewed on Flutter at T1 and on KMP at T2
- **THEN** both events exist in the ledger and the derived card reflects both, folded in `reviewedAt` order

### Requirement: Derived FSRS cards are pull-only
The backend SHALL derive `fsrsCard` state
(`{entityId, entityType, stability, difficulty, due, state, lastEventOpId, updatedAt}`)
server-side by reducing the review-event ledger. No client SHALL
push, upsert, or tombstone an `fsrsCard`; a push containing one MUST be rejected
by the client's own contract layer before any network call.

#### Scenario: Client-side rejection
- **WHEN** application code attempts to enqueue an `fsrsCard` upsert
- **THEN** the contract layer fails with a typed error and nothing reaches the wire

### Requirement: Cursor-based delta pull
`sync-pull` SHALL return `{upserts, deletes, cursor}` per entity type, where
`cursor` is an opaque high-water mark. Pulling with a stored cursor SHALL return
exactly the records changed after it, and an unchanged dataset SHALL return an
empty delta with the same cursor.

#### Scenario: Idempotent catch-up
- **WHEN** a client pulls twice with the same cursor and no writes occurred between
- **THEN** the second delta has zero upserts, zero deletes, and an equal cursor

### Requirement: Additive-only evolution
Any change to v1 SHALL be additive: new optional payload fields or new entity
types only. Renaming, retyping, or removing a field, or changing envelope or LWW
semantics, SHALL require a new protocol version and a user-approved change to
this capability first — before any client ships it.

#### Scenario: Old client meets new field
- **WHEN** a client built before an additive field syncs a record carrying it
- **THEN** sync succeeds and the field survives round-trip via unknown-field passthrough

### Requirement: Golden fixtures are the executable contract
The change SHALL include one recorded fixture per entity type per operation
(push upsert, push delete-tombstone, pull delta, realtime event), captured from
the live deployment as written by the Flutter client. The conformance gate SHALL
validate fixtures against the schemas and fail on any drift.

#### Scenario: Drift detection
- **WHEN** the Flutter client changes a codec field and fresh fixtures are recorded
- **THEN** the conformance gate exits non-zero, naming the entity type and field
