# Tasks: sync (M2)

One step → compile → test → next. Never commit or stage. Ambiguity → `NOTES.md`,
stop. All engine tests run against a fake backend first; the convergence gate
runs against a dedicated Appwrite test project, never the production database.

## 1. Port & adapter
- [x] 1.1 `SyncBackend` port + fake in-memory backend. Test: contract fixtures
      drive the fake identically to recorded responses.
      **Verified** — `SyncBackend.kt` is the envelope-agnostic transport seam
      (push/pull/appendReviews, no `userId`, no ISO-8601 — the production adapter
      is the single place that knows the wire envelope); `FakeSyncBackend.kt` +
      `ProgrammableSyncBackend.kt` are the in-memory oracle pair. `FakeSyncBackendTest`
      (6 tests green) proves the fake enforces the contract scenarios the engine
      depends on: duplicate-push is a no-op, LWW on conflict, tombstone beats an
      earlier upsert, later upsert undeletes, cursored+idempotent pull, append-only
      + deduped reviews.
- [ ] 1.2 Appwrite adapter (Ktor): sync-push/sync-pull/reviews-append/realtime.
      Test: request bodies byte-match fixture pushes. BLOCKED on live backend —
      the adapter is the one component that must talk to a running Appwrite
      deployment, and none is reachable in this env (no Appwrite endpoint
      configured; only an AI orchestrator is).

## 2. Engine
- [x] 2.1 Outbound spool from SyncLog: ordering, clientOpId persistence, retry/
      backoff, wifi policy. Test: crash-retry idempotency scenario.
      **Verified** — `SyncEngine.kt` (203 lines) owns the outbound spool; `SyncEngineTest`
      covers it in 2 tests: `crashRetryIsIdempotent` (push succeeds, ack fails → row
      stays dirty, retry re-pushes the SAME clientOpId, backend applies nothing
      twice) and `ackClearsExactlyTheRowsCovered` (ack clears exactly the applied
      rows). Green on iosSimulatorArm64.
- [x] 2.2 Inbound apply: LWW, tombstones, dirty-guard hold/release. Test:
      keystroke-clobber scenario red/green.
      **Verified** — `SyncEngineTest` covers it in 3 tests: `inboundHoldsUpdateForDirtyEdit_AppliesOnDiscard`
      (remote update held mid-edit, applies on discard), `inboundDroppedOnSave_LocalWriteWins`
      (local later write wins per LWW), `inboundLwwDropsStaleUpdate` (stale inbound
      dropped). Green on iosSimulatorArm64.
- [x] 2.3 Review append path + derived-card inbound precedence. Test: two-client
      drill-day scenario on the fake backend.
      **Verified** — `SyncEngineTest` covers it in 2 tests: `reviewsRouteThroughAppendReviews_NotPush`
      (reviews go through `appendReviews`, order-preserving, never push) and
      `fsrsCardFlowsInboundOnly` (derived card applied inbound, never pushed —
      co-existence law). Green on iosSimulatorArm64.
- [x] 2.4 Cursors, rollback, cold-start backfill, tombstone cleanup. Test:
      cold-start-equals-ancestor fixture check.
      **Verified** — `SyncEngineTest` covers it in 2 tests: `coldStartBackfillsEveryType`
      (cold start backfills every type, cursor advances) and `partialPullRollsBackToPriorCursor`
      (mid-delta failure rolls the cursor back so re-pull is safe). Green on
      iosSimulatorArm64.
- [x] 2.5 Status machine. Test: typed failure surfaces; no unobserved success.
      **Verified** — `SyncEngineTest` covers it in 3 tests: `pushFailureSurfacesTypedFailureWithCounts`
      (typed `Failure.Auth` surfaces with affected counts, not left spinning),
      `networkFailureDefersConnectivity` (→ `AwaitingConnectivity`),
      `successClearsFailureAndReportsNoUnobservedSuccess`. Green on iosSimulatorArm64.

## 3. Gates
- [x] 3.1 `verify_sync.sh`: engine suite + codec suite + fake-backend suite on
      the in-memory oracle pair; print `NOT PROVEN:` for the Appwrite adapter and
      realtime subscribe until a live Appwrite deployment is reachable.
      **Verified** — `tasks/verify_sync.sh` runs the engine (`SyncEngineTest`),
      codec (`SyncCodecRoundTripTest`), and fake-backend (`FakeSyncBackendTest`)
      suites on iosSimulatorArm64; all pass (33 tests). Prints `NOT PROVEN:` for
      the 1.2 Appwrite adapter + realtime subscribe (needs live backend). The
      convergence harness (interleaved two-client replay against an Appwrite test
      project + chaos pass) is deferred with 1.2 — it needs a live backend.
