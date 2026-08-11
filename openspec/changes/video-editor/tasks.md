# Tasks: video-editor (M3)

One step → compile → test → next. Never commit or stage. Ambiguity → `NOTES.md`,
stop. Trim-math and export-machine tests are pure commonMain; seam tests use a
fake composer/exporter.

## 1. Composition & trim math
- [x] 1.1 `Composition` sealed type (trim range, rotation, speed closed set, crop
      rect) with init-time validation. Test: illegal combinations are
      unrepresentable (trimEnd < trimStart, rotation out of range, bad speed).
      **Verified** — `Composition.kt`: `TrimRange`/`Rotation`/`CropRect` reject
      illegal values in `init`; `Speed` is an enum of exactly {0.25,0.5,1.0,1.5,2.0}
      so an out-of-set speed is a compile-time error. 10 `VideoEditorTest` cases
      green (illegal combos throw; boundaries + valid build succeed).
- [x] 1.2 Drift-free trim math: `applyRawDrag` (exact FP accumulation,
      clamp-only-at-bounds) + `snapNormalizedToDuration` (once at resolution) +
      vertical-lift sensitivity. Test: 200 sub-pixel drifts sum to the analytic
      value (within epsilon); the old per-delta snap drifts leftward (regression
      proof).
      **Verified** — `TrimMath.kt` ports the ancestor's `applyRawDrag` +
      `snapNormalizedToDuration` + `trimHandleSensitivity` and keeps the old
      `applyTrimHandleDrag` as the regression baseline. 5 `VideoEditorTest` cases
      green: raw drag lands on the analytic sum (epsilon), old snap lands strictly
      LEFT of it (regression), snap aligns to the quantum, lift reduces
      sensitivity, raw drag clamps at bounds. Mirrors `Formal/Trim.lean
      snapDrag_le_rawDrag`.

## 2. Viewport & crop
- [x] 2.1 Viewport cover-scale min transform + transform clamp + normalized crop
      rect. Test: pan-to-empty-edge is clamped; crop rect tracks a zoomed/panned
      transform.
      **Verified** — `Viewport.kt` ports the ancestor's `VideoEditViewport`
      (`video_edit_geometry.dart`): cover-scale `minScale = max(vw/vidW, vh/vidH)`,
      `clampTransform` bounds scale to [minScale, maxScale] and bounds each axis
      translation so content never reveals an empty edge (`clampAxis`), and
      `normalizedCropRect` derives the crop rect exactly from the clamped
      transform. 10 `ViewportTest` cases green: both pan directions clamp with no
      empty edge, zoom clamps at min (cover) and max, crop rect tracks a
      zoomed/panned transform (visible width = viewport/(scale·videoWidth)),
      crop is centered at rest, rotation swaps oriented size, clamp is
      idempotent.

## 3. Export machine & seam
- [x] 3.1 `ExportProgress` sealed machine (`preparing → composing → initializing →
      encoding → encoding_stalled → done` + `unknown`) with `progress`,
      `stallSeconds`, `waitSeconds`, terminal `done`. Test: phase text is
      exhaustive; done is terminal.
      **Verified** — `ExportProgress.kt` sealed interface with exhaustive phase
      text and terminal `done`. 7 `ExportProgressTest` cases green.
- [x] 3.2 `VideoEditorSeam` interface + fake composer/exporter. Test: export is
      additive (new hash, source preserved); button-guard disables while
      in-flight and re-enables only on terminal state; double-tap yields one
      export.
      **Verified** — expect moved into `Seams.kt` (`com.breakdex.shared`) so its
      FQN matches the three platform actuals; `ExportSession` owns the button
      guard + double-tap guard. 5 `VideoEditorSeamTest` cases green: additive
      export, distinct-composition hashes, button guard, double-tap. All three
      targets (android/ios/wasmJs) compile clean.
- [x] 3.3 Trim-clamped, throttled playback position. Test: playhead clamps to
      trim; sub-tolerance ticks do not notify listeners.
      **Verified** — `PlaybackPosition` is an immutable data class with an
      injected clock (`nowMs`, never a global): [update] clamps the candidate to
      the active trim, emits only when BOTH the ~48ms throttle window elapsed and
      the move exceeds tolerance, else returns null (no repaint). [reClampTo]
      jumps the playhead to a new start that moved past it and re-baselines so no
      spurious emit follows. 13 `PlaybackPositionTest` cases green.

## 4. Native actual & degradation
- [ ] 4.1 iOS AVFoundation actual (composition + export). Test: real export on
      device writes a hash-verified asset; rotation/speed/crop render through the
      platform pipeline.
- [x] 4.2 Honest-degradation actual for web/Android. Test: `compose` returns
      `Failure.Unsupported`; shell renders unavailable state, no crash.
      **Verified** — the android + wasmJs actuals already degrade: `compose`
      returns `Failure.Unsupported`, `export` yields `emptyFlow()` (button
      re-enables, no fake asset, no crash). Degradation tests live in the
      platform sourcesets (`androidUnitTest` + `wasmJsTest`, not commonTest)
      because iOS gets a real non-degrading actual in 4.1. 2 cases green on
      each target.

## 5. Gate
- [x] 5.1 `verify_video_editor.sh`: trim-math + export-machine + seam suites;
      print `NOT PROVEN:` for the AVFoundation actual and device export until
      `shell`.
      **Verified** — `tasks/verify_video_editor.sh` runs the trim-math
      (`VideoEditorTest`), viewport (`ViewportTest`), export-machine
      (`ExportProgressTest`), seam (`VideoEditorSeamTest`), and playback
      (`PlaybackPositionTest`) suites on iosSimulatorArm64; all pass. Prints
      `NOT PROVEN:` for the 4.1 AVFoundation actual and device export (needs
      device + shell).
