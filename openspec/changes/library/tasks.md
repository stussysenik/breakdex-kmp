# Tasks: library (M3)

One step → compile → test → next. Never commit or stage. Ambiguity → `NOTES.md`,
stop.

## 1. Machines
- [ ] 1.1 Arsenal machine: view modes, category/search/filter/sort state,
      month grouping. Test: cycle-and-persist + filter-composition scenarios.
- [ ] 1.2 Move-detail and combo-detail machines (reactive store Flows, ghost
      states, journal/jot, status tag). Test: jot-lands-as-ledger; ghost on
      unresolvable media.
- [ ] 1.3 Sets machine (compose, order, cycle rejection surfaced). Test: mixed
      set round-trip.
- [ ] 1.4 Recently Deleted machine. Test: restore round-trip.

## 2. Compose surfaces
- [ ] 2.1 Glance/Scan/Study layouts + detail screens + sets + recently deleted,
      all rendering machine state only. Test: screenshot tests on fixture
      library (androidUnit + desktop host).

## 3. Gate
- [ ] 3.1 `verify_library.sh`: machine suite + screenshot suite; print
      `NOT PROVEN:` scroll performance until measured on device in `shell`.
