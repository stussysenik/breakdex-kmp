# Move analysis

## ADDED Requirements

### Requirement: Analysis is a first-class typed seam
Move analysis SHALL be exposed through a single `AnalysisSeam` interface in
`shared/commonMain` with `detectPoses`, `segmentPerson`, and `loadSkeleton`
operations, each returning a typed `Result` carrying the kernel's sealed
`Failure`. The iOS actual SHALL back it with Apple Vision + Metal; non-Apple
actuals SHALL return `Failure.Unsupported` rather than throwing or faking data.

#### Scenario: Seam degrades honestly off iOS
- **WHEN** the app runs on a surface without a Vision/Metal actual
- **THEN** `detectPoses` returns `Failure.Unsupported` and the shell renders an
  honest unavailable state — never a fake pose overlay, never a crash

### Requirement: Live pose stream tracks at device frame rate
The iOS actual SHALL deliver normalized (0..1), resolution-independent joint
coordinates at the camera's capture rate (~30fps via `VNDetectHumanBodyPoseRequest`,
17 joints), decoupled from rendering so the UI shell can scale coordinates to
any preview frame size without re-querying the detector.

#### Scenario: Coordinates are resolution-independent
- **WHEN** the preview frame is resized (rotation, sheet presentation)
- **THEN** the shell maps normalized joint points to the new frame with no
  re-detection and no coordinate jump

### Requirement: Analysis state machine is render-driven
The analysis surface SHALL be driven by a `Machine<S,E>` (`Loading → Preview →
Frozen → Comparing`) that consumes the seam and emits render intents. The
machine SHALL never call AVFoundation or Vision directly; transitions are pure
and effects run behind injected adapters.

#### Scenario: Freeze captures the current frame exactly
- **WHEN** the user freezes while in `Preview`
- **THEN** the machine transitions to `Frozen` holding that frame's poses, and
  the pose stream pauses without dropping the held frame

#### Scenario: Resume does not restart the machine
- **WHEN** the user returns to preview from `Frozen`
- **THEN** the machine transitions back to `Preview` and resumes the stream
  from a fresh frame — the prior `Frozen` poses are released

### Requirement: 3D skeleton is rotatable without dropping the stream
The Metal-backed skeleton view SHALL render a rotatable 3D model from the
current pose, and camera/orbital control SHALL be independent of pose detection
so rotating the model never stalls or restarts the detector.

#### Scenario: Rotate while tracking
- **WHEN** the user orbits the 3D skeleton during a live `Preview`
- **THEN** the pose stream keeps delivering frames and the rendered skeleton
  reflects the latest pose at the new viewing angle

### Requirement: Comparison overlays reference on live frame
In `Comparing` the shell SHALL overlay a reference pose (extracted from a chosen
move's video frame via `MediaStore`) on the live or recorded frame and render
per-joint angular error as a visual delta. Reference extraction and the delta
math live behind the seam; the shell only renders.

#### Scenario: Reference comes from a move's own media
- **WHEN** the user picks move M as the reference
- **THEN** the seam extracts M's representative frame pose through
  `MediaStore` (the same handle the drill/capture flows already produce) — no
  new media pipeline

### Requirement: On-device only, privacy preserving
All detection and segmentation SHALL run on-device. No frame leaves the device
for analysis; the seam has no network surface. A frame used for a reference
pose is read from local media only.

#### Scenario: No network in the analysis path
- **WHEN** the device is in airplane mode
- **THEN** live pose detection, segmentation, and comparison all continue to
  work exactly as online
