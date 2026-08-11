# sync.v1 — client-neutral backend protocol

The pinned, additive-only sync contract shared by every client (Flutter, KMP,
any future one) against the single live Appwrite deployment. The backend never
knows which client wrote a record: every client speaks this envelope and these
payload schemas, with the same idempotency and LWW semantics. Pinned from the
live deployment per decision D4 — the Flutter ancestor's codecs are the source
of truth; this document transcribes them.

A student session can implement a conformant client from this document plus the
fixtures alone, with zero access to the Flutter codebase (success criterion).

## Envelope

Every synced record rides in one envelope. A conformant client speaks the **wire**
envelope the Functions accept (live truth, D4); the spec's logical envelope
(`id, userId, updatedAt: ISO-8601, clientOpId, payload`) is satisfied by it —
this section names the mapping so nothing is ambiguous.

### Descriptive record (sync-push)

```
{ localId: string, json: <entity payload>, updatedAt: integer(ms-epoch, UTC),
  clientOpId: string(UUID) }
```

- `localId` ≡ the spec's envelope `id`: stable row identity across the sync
  boundary (UUIDv4; `deckMove` uses the composite `'$deckId:$moveId'`,
  `fsrsCard` `'$entityType:$entityId'`).
- `json` ≡ the spec's envelope `payload`: the entity's full JSON body per its
  schema. Partial patches are not part of v1.
- `updatedAt` is **ms-since-epoch integer (UTC)**, not ISO-8601. It drives
  last-writer-wins for descriptive records and is the reviewEvent's
  `reviewedAt`.
- `clientOpId` is the idempotency key: the backend applies an operation at most
  once per `clientOpId`. Replaying the same op is a no-op and emits no second
  change event.
- `userId` is **not** a per-record field — ownership is implicit in the
  function call (the user's Appwrite session scopes every read/write). So the
  protocol carries no field identifying the writing client (co-existence law):
  a Flutter-written and a KMP-written record for the same entity validate
  identically.

### Tombstone (sync-push delete)

```
{ localId: string, deletedAt: integer(ms-epoch, UTC), clientOpId: string(UUID) }
```

`entityType` is implicit in which table is pushed (not a payload field). A
tombstone wins over any upsert with an earlier `updatedAt` and loses to a later
one (undelete by re-upsert). A hard delete never crosses the protocol.

### reviewEvent (reviews-append)

```
{ localId: string, entityId: string, entityType: move|combo,
  rating: integer(0–3), reviewedAt: integer(ms-epoch, UTC),
  clientOpId: string(UUID) }
```

The domain fields are lifted out of `json` (not nested) and `reviewedAt` is the
record clock. `rating` is the **integer FSRS index** (0=again … 3=easy), not the
string enum — the backend's derive folds on the index. `clientOpId` is the
review's own `id` (natural idempotency key).

## Entity payload schemas

v1 defines exactly these synced entity types (the closed set, transcribed from
`lib/core/sync/codecs/*_codec.dart`): `move`, `combo`, `comboMove`, `deck`,
`deckMove`, `moveNoteEntry`, `comboNoteEntry`, `reviewEvent`, `fsrsCard`,
`tombstone`. A payload field not named by its schema SHALL be preserved verbatim
by clients (unknown-field passthrough) and never invented.

Date fields are **ms-since-epoch integers (UTC)** unless noted. `BigInt` values
cross as lossless decimal strings. `videoFileSize` is the only such field.

**Media stays out of band.** No payload ever carries video bytes or base64 media
— only relative paths, provider pointers (Drive file id / object key), and
`contentHash`. Video bytes never flow through this sync contract (co-existence
law, decision I5); they move over a separate media channel keyed on the pointer.

---

### move

Source: `move_codec.dart` → `moveToSyncJson`. LWW descriptive record.

```json
{
  "name":            { "type": "string" },
  "learningState":   { "type": "string" },
  "category":        { "type": "string" },
  "videoPath":       { "type": ["string","null"] },
  "originalVideoName":   { "type": ["string","null"] },
  "managedAlbumAssetId": { "type": ["string","null"] },
  "managedAlbumFilename":{ "type": ["string","null"] },
  "managedAlbumName":    { "type": ["string","null"] },
  "notes":           { "type": ["string","null"] },
  "imagePaths":      { "type": ["string","null"], "description": "JSON-encoded list of image paths" },
  "contentHash":     { "type": ["string","null"] },
  "count":           { "type": "integer" },
  "videoFileSize":   { "type": ["string","null"], "description": "BigInt as lossless decimal string" },
  "archivedAt":      { "type": ["integer","null"], "description": "ms since epoch (UTC)" },
  "archiveReason":   { "type": ["string","null"] },
  "videoCreationDate": { "type": ["integer","null"], "description": "ms since epoch (UTC)" },
  "createdAt":       { "type": "integer", "description": "ms since epoch (UTC)" }
}
```

Required: `name`, `learningState`, `category`, `count`, `createdAt`.

---

### combo

Source: `combo_codec.dart` → `comboToSyncJson`. LWW descriptive record.

```json
{
  "name":          { "type": "string" },
  "notes":         { "type": ["string","null"] },
  "activeVideoPath": { "type": ["string","null"] },
  "contentHash":   { "type": ["string","null"] },
  "status":        { "type": "string" },
  "createdAt":     { "type": "integer }
}
```

Required: `name`, `status`, `createdAt`. Default on decode (absent →): `status`
`"idea"`.

---

### comboMove

Source: `combo_codec.dart` → `comboMoveToSyncJson`. LWW descriptive record. The
combo-step join. No `createdAt`; `updatedAt` is the LWW clock.

```json
{
  "comboId":       { "type": "string" },
  "moveId":        { "type": "string" },
  "sequenceIndex": { "type": "integer" },
  "count":         { "type": "integer" }
}
```

Required: all. Default on decode (absent →): `count` `1`.

---

### deck

Source: `deck_codec.dart` → `deckToSyncJson`. LWW descriptive record. Appwrite-only.

```json
{
  "name":           { "type": "string" },
  "deckType":       { "type": "string" },
  "filterCriteria": { "type": ["string","null"] },
  "sessionSize":    { "type": ["integer","null"] },
  "createdAt":      { "type": "integer" }
}
```

Required: `name`, `deckType`, `createdAt`. Default on decode (absent →):
`deckType` `"smart"`.

---

### deckMove

Source: `deck_codec.dart` → `deckMoveToSyncJson`. LWW descriptive record. The
deck-move join; the table has no synthetic id, so its wire identity is the
composite `'$deckId:$moveId'` (carried in the envelope `id`, not the payload).
No `createdAt`; `updatedAt` is the LWW clock.

```json
{
  "deckId": { "type": "string" },
  "moveId": { "type": "string" }
}
```

Required: both.

---

### moveNoteEntry

Source: `note_entry_codec.dart` → `moveNoteEntryToSyncJson`. LWW descriptive
record. Appwrite-only. The single `notes` column on moves rides inside `move`;
this is the multi-entry note table.

```json
{
  "moveId":    { "type": "string" },
  "body":      { "type": "string" },
  "createdAt": { "type": "integer" }
}
```

Required: all.

---

### comboNoteEntry

Source: `note_entry_codec.dart` → `comboNoteEntryToSyncJson`. LWW descriptive
record. Appwrite-only.

```json
{
  "comboId":   { "type": "string" },
  "body":      { "type": "string" },
  "kind":      { "type": "string" },
  "videoPath": { "type": ["string","null"] },
  "videoHash": { "type": ["string","null"] },
  "createdAt": { "type": "integer" }
}
```

Required: `comboId`, `body`, `kind`, `createdAt`. Default on decode (absent →):
`kind` `"jot"`.

---

### reviewEvent

Source: `review_codec.dart` → `reviewToSyncRecord`. **Append-only** ledger entry,
never updated, never tombstoned, never re-ordered. `clientOpId` is the review's
own `id` (natural idempotency key). `reviewedAt` is the envelope `updatedAt`.

```json
{
  "entityId":   { "type": "string" },
  "entityType": { "type": "string", "enum": ["move","combo"] },
  "rating":     { "type": "integer", "minimum": 0, "maximum": 3,
                  "description": "FSRS rating index: 0=again … 3=easy" }
}
```

Required: all.

> **rating encoding note.** The spec's reviewEvent requirement writes the rating
> as the string enum `AGAIN|HARD|GOOD|EASY`; the codec crosses it as the integer
> index (0–3). The integer index is the wire truth (the backend's FSRS derive
> folds on the index). See `openspec/changes/contract/NOTES.md` F2.

---

### fsrsCard

Source: `fsrs_card_codec.dart` → `fsrsCardFromSyncRecord`. **Decode-only, by
design** (decision I4): an FSRS card is a pure reduction of the entity's
review-event log, derived server-side. No client pushes, upserts, or tombstones
an `fsrsCard`; a push containing one is rejected by the client's own contract
layer before any network call. Identity is the composite `(entityType, entityId)`
→ envelope `id` `'$entityType:$entityId'`; `lastEventOpId` is the idempotency key.

```json
{
  "entityId":      { "type": "string" },
  "entityType":    { "type": "string" },
  "stability":     { "type": "number" },
  "difficulty":    { "type": "number" },
  "due":           { "type": "integer", "description": "ms since epoch (UTC)" },
  "state":         { "type": "integer", "minimum": 1, "maximum": 3,
                     "description": "1=learning, 2=review, 3=relearning" },
  "lastEventOpId": { "type": "string" }
}
```

Required: all. A derived card has folded ≥ 1 event, so `state` is never the
DB-only `0`=new.

---

### tombstone

Source: `sync_backend.dart` → `SyncTombstone` / `appwrite_sync_backend.dart`
`_tombstoneArg`. A soft-delete marker; removal is a tombstone, never a hard
delete, so user state is recoverable and reconcilable.

```json
{
  "id":        { "type": "string" },
  "deletedAt": { "type": "integer", "description": "ms since epoch (UTC)" },
  "clientOpId": { "type": "string" }
}
```

Required: all. `entityType` is **not** a payload field — it is contextual, known
from which entity table's delta delivered the tombstone (on decode the live
backend sets `type` from the decoding context, not from the map). A tombstone
wins over any upsert with an earlier `updatedAt` and loses to a later one
(undelete by re-upsert).

> **tombstone note.** The spec's tombstone requirement lists `{id, entityType,
> deletedAt, clientOpId}`; the wire sends `{localId, deletedAt, clientOpId}`
> with `entityType` implicit in the pushed table (not a payload field). The
> payload schema above follows the wire (the truth); see the tombstone envelope
> above.

---

## Function contracts

The sync Functions a client calls. Descriptive entities share `sync-push` /
`sync-pull`; `reviewEvent` and `fsrsCard` are served by dedicated paths.
`fsrsCard` has no push path (decode-only, decision I4). Table names are the
closed set the Functions accept.

Descriptive tables: `moves`, `combos`, `comboMoves`, `decks`, `deckMoves`,
`moveNoteEntries`, `comboNoteEntries`. Direct-read tables: `reviewEvents`,
`fsrsCards`.

### sync-push

Push upserts and deletes for one descriptive table.

Request `{table: string, upserts: record[], deletes: tombstone[]}` where
`record` and `tombstone` are the envelopes above. `clientOpId` makes each
upsert/delete idempotent. An empty `upserts`+`deletes` is a no-op (the client
should skip the call).

The client's contract layer MUST reject a push whose `table` is not in the
closed descriptive set, or that carries an `fsrsCard` or `reviewEvent` — those
are served by other paths.

### sync-pull

Pull a delta for one descriptive table since a cursor.

Request `{table: string, since?: integer(ms-epoch)}` (`since` omitted ⇒ full
pull). Response `{upserts: record[], deletes: tombstone[], cursor: integer
(ms-epoch) | null}` — `cursor` is the high-water mark (max `updatedAt` across
returned rows, or `since` unchanged when the delta is empty). Pulling twice with
the same cursor and no writes between returns zero upserts, zero deletes, and an
equal cursor.

### reviews-append

Append-only review ledger. Request `{events: reviewEvent[]}` (the reviewEvent
envelope above). The backend dedupes by `clientOpId` (the review's own `id`);
a replayed event is a no-op. The ledger is append-only: no updates, no
tombstones, no re-ordering — it is the sole input to server-side FSRS derive.
`reviewEvent` has no pull Function; it is read directly from the `reviewEvents`
table (cursor = max `reviewedAt`).

### fsrsCard (pull only)

No push path. Read directly from the `fsrsCards` table; cursor = max
`updatedAt`. A client MUST reject any attempt to push an fsrsCard before any
network call (the contract layer fails with a typed error).

## Record-level LWW

Conflict resolution is last-writer-wins at record granularity, keyed on the
envelope `updatedAt`. The later `updatedAt` wins; the loser is not field-merged.
Deletes propagate exclusively as tombstones. A hard delete never crosses the
protocol.

`clientOpId` makes a push idempotent (at-most-once apply). `id` preserves the
stable local row identity across the sync boundary.

## Cursor-based delta pull

`sync-pull` (and the direct-read paths for `reviewEvent` / `fsrsCard`) returns
`{upserts, deletes, cursor}` per entity type, where `cursor` is the
ms-since-epoch integer high-water mark (max clock across returned rows, or the
`since` cursor unchanged when the delta is empty). Pulling with a stored cursor
returns exactly the records changed after it; an unchanged dataset returns an
empty delta with the same cursor.

## Additive-only evolution

Any change to v1 is additive: new optional payload fields or new entity types
only. Renaming, retyping, or removing a field, or changing envelope or LWW
semantics, requires a new protocol version and a user-approved change to this
capability first — before any client ships it. A client built before an
additive field syncs a record carrying it and the field survives round-trip via
unknown-field passthrough.

## Golden fixtures

One recorded fixture per entity type per operation (push upsert, push
delete-tombstone, pull delta, realtime event), captured from the live deployment
as written by the Flutter client — the executable truth this document explains.
See `protocol/fixtures/sync.v1/` (contract 2.1) and the conformance gate
`tasks/verify_contract.sh` (contract 3.1).
