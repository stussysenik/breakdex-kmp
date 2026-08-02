# Tasks: capture (M3)

One step → compile → test → next. Never commit or stage. Ambiguity → `NOTES.md`,
stop.

## 1. Machines
- [ ] 1.1 Move-creation machine (pick → trim? → metadata → save), flow-order
      preference honored. Test: bytes-preserved property on fixture files.
- [ ] 1.2 Picker model with four-slot tiles + contentHash membership. Test:
      same-file-twice scenario.
- [ ] 1.3 Combo-creation machine + beat-grid math (pure). Test: grid-mirrors-
      counts numbers exact.
- [ ] 1.4 Duplicate flow. Test: duplicate-lineage scenario.

## 2. Surfaces
- [ ] 2.1 Add fork + move/combo flow screens over the machines. Test:
      screenshot suite; step count ≤3 beyond naming asserted in flow test.

## 3. Gate
- [ ] 3.1 `verify_capture.sh`: suites above; print `NOT PROVEN:` camera capture
      until exercised on device in `shell`.
