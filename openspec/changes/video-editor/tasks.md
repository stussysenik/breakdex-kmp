# Tasks: video-editor (M3)

One step → compile → test → next. Never commit or stage. Ambiguity → `NOTES.md`,
stop. Trim-math and export-machine tests are pure commonMain; seam tests use a
fake composer/exporter.

## 1. Composition & trim math
- [ ] 1.1 `Composition` sealed type (trim range, rotation, speed closed set, crop
      rect) with init-time validation. Test: illegal combinations are
      unrepresentable (trimEnd < trimStart, rotation out of range, bad speed).
- [ ] 1.2 Drift-free trim math: `applyRawDrag` (exact FP accumulation,
      clamp-only-at-bounds) + `snapNormalizedToDuration` (once at resolution) +
      vertical-lift sensitivity. Test: 200 sub-pixel drifts sum to the analytic
      value (within epsilon); the old per-delta snap drifts leftward (regression
      proof).

## 2. Viewport & crop
- [ ] 2.1 Viewport cover-scale min transform + transform clamp + normalized crop
      rect. Test: pan-to-empty-edge is clamped; crop rect tracks a zoomed/panned
      transform.

## 3. Export machine & seam
- [ ] 3.1 `ExportProgress` sealed machine (`preparing → composing → initializing →
      encoding → encoding_stalled → done` + `unknown`) with `progress`,
      `stallSeconds`, `waitSeconds`, terminal `done`. Test: phase text is
      exhaustive; done is terminal.
- [ ] 3.2 `VideoEditorSeam` interface + fake composer/exporter. Test: export is
      additive (new hash, source preserved); button-guard disables while
      in-flight and re-enables only on terminal state; double-tap yields one
      export.
- [ ] 3.3 Trim-clamped, throttled playback position. Test: playhead clamps to
      trim; sub-tolerance ticks do not notify listeners.

## 4. Native actual & degradation
- [ ] 4.1 iOS AVFoundation actual (composition + export). Test: real export on
      device writes a hash-verified asset; rotation/speed/crop render through the
      platform pipeline.
- [ ] 4.2 Honest-degradation actual for web/Android. Test: `compose` returns
      `Failure.Unsupported`; shell renders unavailable state, no crash.

## 5. Gate
- [ ] 5.1 `verify_video_editor.sh`: trim-math + export-machine + seam suites;
      print `NOT PROVEN:` for the AVFoundation actual and device export until
      `shell`.
