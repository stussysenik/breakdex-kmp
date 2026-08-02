# Tasks: shell (M6)

One step → compile → test → next. Never commit or stage. Ambiguity → `NOTES.md`,
stop. D2/D6 must be `agreed` before task 2.1/3.1 start. The user visually
reviews each shell — no self-certified visual gate.

## 1. Shared chrome
- [ ] 1.1 Navigation graph + tab shell + mode routing + restoration (common
      Compose). Test: mode-routing scenario.
- [ ] 1.2 Settings IA surfaces over Prefs machines, live-apply. Test:
      label-rename propagation.
- [ ] 1.3 Auth entry, entitlement wrapper, update-required mode. Test:
      never-a-wall flow test; gate truth table.

## 2. Android
- [ ] 2.1 Seam actuals (Media3 playback/trim, CameraX, shake, share,
      notifications, secure store, driver) + smoke gate. Test: capture→drill
      happy path on emulator.

## 3. iOS
- [ ] 3.1 Seam actuals (AVFoundation, pickers, share, notifications, Keychain,
      native driver) + smoke gate via FlowDeck. Test: same happy path on
      simulator. USER: review media scrubbing feel (D2 falsifier watch).

## 4. Web
- [ ] 4.1 Seam actuals (OPFS driver, cookie session, drag-drop import,
      download export) + degradation surfaces + smoke gate. Test: web-trim
      degradation scenario; offline reload keeps library.

## 5. Ship
- [ ] 5.1 `distribute.sh` (web/aab/apk/ios-archive), single version source.
      Test: version-singularity check.
- [ ] 5.2 Root `verify.sh` + `status.sh` wiring all subsystem gates in wave
      order. Test: seeded failure in any subsystem turns the root gate red.
- [ ] 5.3 USER: visual approval of all three shells — the M6 gate.
