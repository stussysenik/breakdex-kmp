# Tasks: sync (M2)

One step → compile → test → next. Never commit or stage. Ambiguity → `NOTES.md`,
stop. All engine tests run against a fake backend first; the convergence gate
runs against a dedicated Appwrite test project, never the production database.

## 1. Port & adapter
- [ ] 1.1 `SyncBackend` port + fake in-memory backend. Test: contract fixtures
      drive the fake identically to recorded responses.
- [ ] 1.2 Appwrite adapter (Ktor): sync-push/sync-pull/reviews-append/realtime.
      Test: request bodies byte-match fixture pushes.

## 2. Engine
- [ ] 2.1 Outbound spool from SyncLog: ordering, clientOpId persistence, retry/
      backoff, wifi policy. Test: crash-retry idempotency scenario.
- [ ] 2.2 Inbound apply: LWW, tombstones, dirty-guard hold/release. Test:
      keystroke-clobber scenario red/green.
- [ ] 2.3 Review append path + derived-card inbound precedence. Test: two-client
      drill-day scenario on the fake backend.
- [ ] 2.4 Cursors, rollback, cold-start backfill, tombstone cleanup. Test:
      cold-start-equals-ancestor fixture check.
- [ ] 2.5 Status machine. Test: typed failure surfaces; no unobserved success.

## 3. Gates
- [ ] 3.1 `verify_sync.sh`: engine suite + convergence harness (interleaved
      two-client replay) against the test project; chaos pass (kill mid-batch).
      Print `NOT PROVEN:` for realtime subscribe if only polled in CI.
      Test: harness end states field-identical.
