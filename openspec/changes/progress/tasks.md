# Tasks: progress (M5)

One step → compile → test → next. Never commit or stage. Ambiguity → `NOTES.md`,
stop.

## 1. Projections
- [ ] 1.1 Stat projections (states, distribution, retention, streak, top-5,
      due summary). Test: purity property + delete-proof scenario.
- [ ] 1.2 Calendar heat-map + drilldown model. Test: SQL-oracle match on 1k
      fixture.
- [ ] 1.3 Stats Summary text export. Test: golden file.

## 2. Aura & labs
- [ ] 2.1 Aura link/preset machines + surfaces. Test: one-default transaction.
- [ ] 2.2 Labs machines (kanban, quicklog, milestones) + surfaces. Test:
      lab-deletion-is-shallow.
- [ ] 2.3 Achievement recompute job on review commit. Test: tier thresholds
      table-driven.

## 3. Backup
- [ ] 3.1 JSON export/import (Replace-All | Merge) + Clear-Data auto-backup.
      Test: replace-all fidelity round-trip.

## 4. Gate
- [ ] 4.1 `verify_progress.sh`: all suites; print `NOT PROVEN:` for share-sheet
      delivery of exports until `shell`.
