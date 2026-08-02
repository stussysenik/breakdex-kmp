# Tasks: drill (M4)

One step → compile → test → next. Never commit or stage. Ambiguity → `NOTES.md`,
stop.

## 1. Engine
- [ ] 1.1 Export golden vectors from the ancestor (scripted, re-runnable) into
      `protocol/fixtures/fsrs/`. Test: vectors load and cover all four states ×
      four ratings × settings variants.
- [ ] 1.2 Kotlin FSRS engine + settings clamps. Test: vector replay gate green.

## 2. Loop
- [ ] 2.1 Launcher machines (state-based due-now grouping, decks smart/manual,
      sessionSize). Test: cardless-counts-as-New.
- [ ] 2.2 Session machine (reveal-first, commit → card + append + visible
      state, refresh-keeps-position). Test: commit-drives-state; offline
      session ledger-order property.
- [ ] 2.3 Settings surface machine (non-destructive edits, reset). Test:
      edit-touches-no-cards.

## 3. Modes
- [ ] 3.1 Party machine (shake seam, timing curve, no-write rule). Test:
      party-writes-nothing; timing curve unit test.
- [ ] 3.2 Battle machine + persistence. Test: session-persists-once.
- [ ] 3.3 Due-reminder scheduler behind Notifier seam, opt-in. Test: no
      notification when due-count 0 or opted out.

## 4. Gate
- [ ] 4.1 `verify_drill.sh`: parity gate + suites; print `NOT PROVEN:` shake
      hardware and notification delivery until `shell`.
