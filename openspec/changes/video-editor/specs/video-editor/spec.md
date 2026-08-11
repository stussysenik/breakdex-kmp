# Video editor

## ADDED Requirements

### Requirement: Editor is a typed seam over the media pipeline
The editor SHALL be exposed through a `VideoEditorSeam` interface in
`shared/commonMain` with `compose(config): Result<Composition, Failure>` and
`export(composition): Flow<ExportProgress>` operations. The seam consumes the
same `MediaStore` handles the capture/drill flows produce — no new media
pipeline. Export writes a new content-addressed asset; the source bytes are
never modified.

#### Scenario: Export is additive
- **WHEN** the user exports a trimmed/rotated clip
- **THEN** a new hash backs the resulting move and the original hash remains
  resolvable until normal cleanup rules retire it

### Requirement: Composition is a closed algebraic type
An editor composition SHALL be a sealed type capturing trim range (normalized
0..1 start/end), rotation (0..360), speed (a closed set {0.25, 0.5, 1.0, 1.5,
2.0}, default 1.0), and crop rect (normalized). Illegal combinations (trim start
≥ end, rotation outside 0..360, speed outside the closed set) SHALL be
unrepresentable.

#### Scenario: Trim range is validated at the type level
- **WHEN** a composition is constructed with `trimEnd < trimStart`
- **THEN** it is a compile-time / init-time error, never a runtime clamp that
  silently hides a logic bug

### Requirement: Trim handles are drift-free
Drag accumulation SHALL use a raw, drift-free accumulator (`applyRawDrag`) that
adds exact floating-point deltas and clamps only at the bounds — never snapping
to a per-frame quantum on each step. Snapping (`snapNormalizedToDuration`) SHALL
apply once at drag resolution, not per delta, so repeated small drifts do not
bias the handle leftward.

#### Scenario: Many small drifts do not accumulate error
- **WHEN** the user drags a trim handle in 200 sub-pixel steps
- **THEN** the final position equals the analytically summed delta clamped to
  bounds (within floating-point epsilon) — no leftward bias

#### Scenario: Vertical lift enables fine scrubbing
- **WHEN** the user lifts a finger vertically while dragging a handle
- **THEN** sensitivity reduces proportionally to lift distance so a coarse
  gesture becomes frame-accurate without releasing and re-grabbing

### Requirement: Crop/zoom/pan stays in-bounds
The viewport SHALL compute a minimum scale that covers the target aspect ratio
without empty edges and clamp every transform so the video content never pans or
zoomes past its own bounds. The normalized crop rect SHALL track the live
(zoomed, panned) transform exactly.

#### Scenario: Pan is clamped
- **WHEN** the user pans the video until it would reveal an empty edge
- **THEN** the transform is clamped and no empty edge is ever shown

### Requirement: Export progress is an honest state machine
`ExportProgress` SHALL be a sealed type with phases `preparing → composing →
initializing → encoding → encoding_stalled → done` plus `unknown`, each carrying
a normalized `progress` (0..1) and, where relevant, `stallSeconds` /
`waitSeconds`. The shell renders phase-appropriate text and SHALL never invent
a phase the seam did not emit.

#### Scenario: Stall is surfaced, not hidden
- **WHEN** export stalls on a slow device
- **THEN** the seam emits `encoding_stalled` with `stallSeconds`, and the shell
  shows a "slow device" message rather than a frozen progress bar

#### Scenario: Done is terminal
- **WHEN** the seam emits `done`
- **THEN** progress is 1.0, the export button re-enables, and no further phase
  follows until a new export begins

### Requirement: Export button guards
The export control SHALL be disabled while an export is in flight OR the editor
is not ready. Re-enabling SHALL require the in-flight export to reach a terminal
state (`done` or failure) — never a timer, never an optimistic guess.

#### Scenario: Double-tap is impossible
- **WHEN** the user taps Export twice rapidly
- **THEN** the second tap is ignored because the button is disabled on the
  first, and exactly one export runs

### Requirement: Playback position respects trim boundaries
During preview, the playhead SHALL clamp to the active trim range; changing the
trim SHALL re-clamp the current position. Position updates SHALL be throttled
(~48ms) and SHALL NOT notify listeners when the change is below a small
tolerance, so per-frame ticks do not thrash the UI.

#### Scenario: Playhead stays inside the trim
- **WHEN** the trim start moves past the current playhead
- **THEN** the playhead jumps to the new start and playback continues from there

### Requirement: Native export actuals, honest degradation elsewhere
The iOS actual SHALL back composition and export with AVFoundation so the
preview, rotation, speed, and crop are rendered by the platform pipeline. Web/Android
actuals without a composition engine SHALL return `Failure.Unsupported` and the
shell SHALL show an honest unavailable state — never a fake export, never a
crash.

#### Scenario: Editor degrades honestly off iOS
- **WHEN** the app opens the editor on a surface without an AVFoundation actual
- **THEN** `compose` returns `Failure.Unsupported` and the shell renders an
  honest unavailable state
