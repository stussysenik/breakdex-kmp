# Notes: contract (M1)

Findings, deviations, and discrepancies encountered while transcribing the
contract. Per tasks.md: discrepancies between codecs, live rows, and docs are
findings here — **the live deployment is truth** (decision D4). Nothing in this
file is papered over in the protocol doc.

## F1. Envelope wire encoding vs. the spec's logical envelope

**Status:** resolved in `protocol/sync.v1.md` (contract 1.2). The doc now leads
with the wire envelope and names the logical↔wire mapping explicitly.

The sync-protocol spec defines the logical envelope as
`{id, userId, updatedAt: ISO-8601 string, clientOpId, payload}`. The live
Appwrite transport (`appwrite_sync_backend.dart` `_recordArg` / `_decodeRecord`)
actually marshals a record as:

```
{ localId, json, updatedAt: <ms-since-epoch integer>, clientOpId }
```

Differences:
- `updatedAt` is an **ms-since-epoch integer**, not an ISO-8601 string.
- The payload nests at **`json`**, not `payload`.
- There is **no per-record `userId` field** — ownership is implicit in the
  function call (the user's Appwrite session / collection), not carried in the
  record arg.
- The record arg calls identity **`localId`**, not `id`.

The entity `json` payloads in `protocol/sync.v1.md` are byte-identical across
both representations — only the envelope's date format and field names differ.
So this is an envelope-representation discrepancy, not a payload one. The
payload schemas in `sync.v1.md` are correct as transcribed from the codecs.

The spec's `tombstone` shape (`{id, entityType, deletedAt, clientOpId}`) matches
the live `SyncTombstone` and `_tombstoneArg` exactly (ms-epoch `deletedAt`).

## F2. reviewEvent `rating`: integer index vs. string enum

**Status:** resolved in `protocol/sync.v1.md` (contract 1.2). The reviewEvent
envelope documents `rating` as the integer FSRS index (0–3) and notes the
backend's derive folds on the index.

The spec's reviewEvent requirement writes `rating` as the string enum
`AGAIN|HARD|GOOD|EASY`. The codec (`review_codec.dart` `reviewToSyncRecord`)
crosses it as the **integer index** (0=again … 3=easy):

```dart
'rating': ReviewRating.fromString(r.rating).index,
```

The integer index is the wire truth: the backend's FSRS derive folds on the
rating's DB index, not its string label. The spec requirement text is wrong
about the encoding; the codec is right. `sync.v1.md` documents the integer
encoding (the truth) and flags the spec mismatch here.

## F3. reviewEvent `reviewedAt` is the envelope clock

**Status:** informational.

A review carries no payload-level timestamp. `reviewedAt` **is** the envelope
`updatedAt` (`review_codec.dart`: `updatedAt: r.reviewedAt`, and the spec notes
"`reviewedAt` is `SyncRecord.updatedAt`"). So the ledger orders by the envelope
clock, and the payload is just `(entityId, entityType, rating)`. Documented in
the reviewEvent schema.

## F4. fsrsCard is decode-only; identity is composite

**Status:** informational — guards a client-side rejection (contract 1.2 / sync).

`fsrsCard` has no encode direction (`_decodeFsrsCardRow` only). Its envelope
id is the composite `'$entityType:$entityId'` and its idempotency key is
`lastEventOpId`. A client must reject any attempt to push an fsrsCard before
any network call (spec "Client-side rejection" scenario). This is why the
contract layer, not just the codec, enforces it.
