# Proposal: video-editor

> **Depends on: D2 (SwiftUI iOS shell, agreed), `media` (import pipeline +
> content-addressed masters the editor reads and writes). M3, slotted after
> `capture`. Native first on iOS via AVFoundation; the ancestor's editor is the
> parity baseline for behavior, not code.**

## Why
A breaker captures a clip, then trims it to the move, rotates a sideways
recording, crops to the action, or slows a fast phrase to study it. The Flutter
editor does all of this through a hand-rolled `com.breakdex/video_export`
MethodChannel plus drift-prone trim math — functional, but the export path is a
black box the UI thread owns, and the same editor can't reach Android/Web
without re-gluing the channel.

This change makes the video editor a **first-class typed seam** in the shared
core, surfaced the same way on every platform through one `VideoEditorSeam`
interface, with the iOS actual backed by AVFoundation. The KMP bet pays off in
three concrete ways the ancestor couldn't reach:

1. **Drift-free trim** — the ancestor's per-delta quantum snapping biased
   handles leftward; the spec mandates a raw accumulator with clamp-only-at-bounds,
   proven by a regression test that the old behavior drifted and the new one
   doesn't.
2. **Honest export state** — a sealed `ExportProgress` machine replaces the
   stringly-typed `phase` field, so stalls and the done-terminal state are
   exhaustive and the shell can't render a phase the seam never emitted.
3. **Additive, content-addressed output** — export writes a new hash and the
   master is never mutated, so the editor reuses the exact same durability
   model (`media`) that import already proved.

## What Changes
- **`VideoEditorSeam` interface** (commonMain) — `compose(config)` and
  `export(composition): Flow<ExportProgress>`, each carrying the kernel's sealed
  `Failure`. One interface, per-platform actuals.
- **Composition as a closed algebraic type** — trim range, rotation (0..360),
  speed (closed set, default 1.0), crop rect; illegal combinations
  unrepresentable.
- **Drift-free trim math** — `applyRawDrag` (exact floating-point accumulation,
  clamp only at bounds) vs `snapNormalizedToDuration` (once at resolution).
  Vertical-lift sensitivity reduction for fine scrubbing.
- **In-bounds crop/zoom/pan** — viewport computes a cover-scale min transform
  and clamps every transform so no empty edge is ever revealed; normalized crop
  rect tracks the live transform.
- **`ExportProgress` sealed machine** — `preparing → composing → initializing →
  encoding → encoding_stalled → done` + `unknown`, with `progress`,
  `stallSeconds`, `waitSeconds`; done is terminal.
- **Export-button guard** — disabled while in-flight or not ready; re-enable
  requires a terminal export state.
- **Trim-clamped playback** — playhead clamps to the active trim; throttled
  (~48ms), tolerance-gapped position updates so per-frame ticks don't thrash.
- **iOS actual** — AVFoundation-backed composition and export; preview,
  rotation, speed, crop rendered by the platform pipeline.
- **Honest degradation** — web/Android actuals return `Failure.Unsupported`;
  shell renders an honest unavailable state.

## Dependencies
- `media` (import pipeline, content-addressed masters, `MediaStore` handles).
- `kernel` (Machine runtime, Failure algebra, the seam pattern).
- `shell` (the SwiftUI surface hosting the editor and export progress).

## Non-goals
- No multi-track / overlay / text / audio-mix editing (single-clip
  trim/rotate/speed/crop only — the ancestor's scope, matched exactly).
- No custom export encoder (AVFoundation only).
- No Android/Web export actual in v1 (they degrade honestly; a future change
  names one).
- No pose/move-analysis overlay in the editor (that is the `analysis` change).

## Success criteria
- A move's video can be trimmed, rotated, sped, and cropped on iOS through
  `VideoEditorSeam`, and export writes a new content-addressed asset while the
  original hash stays resolvable.
- The drift regression test proves the raw accumulator does not bias leftward
  where the old per-delta snap did.
- Export progress is exhaustive: a stall surfaces as `encoding_stalled`, and
  `done` is terminal (button re-enables, no further phase).
- On web/Android, opening the editor shows an honest "not available on this
  surface" state — `Failure.Unsupported`, no crash, no fake export.
