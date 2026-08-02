# Tasks: media (M3)

One step → compile → test → next. Never commit or stage. Ambiguity → `NOTES.md`,
stop. All durability tests run on a temp filesystem fixture.

## 1. Runtime
- [ ] 1.1 Import pipeline (copy, hash, thumbnail seam, manifest row, atomic
      commit). Test: crash-mid-import scenario via injected failure points.
- [ ] 1.2 Playback coordinator. Test: second-player-preempts.
- [ ] 1.3 Trim port + additive-result semantics (actuals in `shell`). Test:
      trim-is-additive with a fake trimmer.

## 2. Durability
- [ ] 2.1 Path declarations + materializers + atomic rename. Test: rename-heals.
- [ ] 2.2 Resolution chain with typed ghost states. Test: semantic-copy-lost.
- [ ] 2.3 Write guard + layered cleanup + quarantine. Test: foreign-file
      quarantine; grep gate proves all writes route through the guard.
- [ ] 2.4 Two-copy gatekeeper + circuit breaker + Space Manager machine.
      Test: under-replicated refusal; breaker threshold property test.
- [ ] 2.5 `AssetStorageProvider` port + fake provider + operation queue.
      Test: verified-means-re-hashed.

## 3. Gate
- [ ] 3.1 `verify_media.sh`: full lifecycle script (import→rename→corrupt→heal→
      delete→quarantine) + suites; print `NOT PROVEN:` for real provider
      adapters and device filesystems until `shell`.
