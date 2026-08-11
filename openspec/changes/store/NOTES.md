# Notes: store (M2)

Findings and deliberate deviations encountered while transcribing the store from
the ancestor's Drift schema. The ancestor is the structural source of truth for
column names, types, and constraints; the contract (`sync.v1.md`) is the
correctness oracle for anything that crosses the wire.

## N1. Timestamps are epoch-millis here, epoch-seconds in the ancestor

The ancestor stores every `DateTimeColumn` as **epoch-seconds** integer
(`strftime('%s', 'now')`, Drift `currentDateAndTime`). The sync.v1 wire format
(ms-epoch integer, per `protocol/sync.v1.md` and contract NOTES.md F1) is the
only cross-client requirement. To make the store serialize to the wire with
**zero conversion loss at the boundary**, every timestamp column in this store
is **epoch-milliseconds** `Long`.

This is a deliberate on-disk convention change, NOT a protocol change. The sync
codec is the single place that knows about it: it reads/writes the raw Long and
treats it as ms-epoch on the wire. No other code converts. The ancestor's
seconds-based storage never leaks across the wire (the codec there multiplies),
so the two clients still reconcile identical ms-epoch values.

Implication: do NOT copy literal second-epoch test fixtures from the ancestor
without scaling by 1000. The store's own fixtures are ms-epoch.

## N2. No ON CONFLICT DO UPDATE (upsert) — sqlite_3.18 dialect

SQLDelight's default Sqlite dialect is 3.18, whose grammar does not include
`ON CONFLICT ... DO UPDATE` (upsert arrived in SQLite 3.24). So any "write only
if changed / last-writer-wins" rule is enforced in the **domain layer**, not in a
SQL upsert. For fsrs_cards this is exactly right: the store spec says a
server-derived card wins over a local value, and that comparison (incoming card
vs. stored card) is domain logic — it lives in store 2.1, not in a query. Where
the ancestor relied on a SQL upsert, this store does the equivalent compare-then-
write in Kotlin behind a single repository call.
