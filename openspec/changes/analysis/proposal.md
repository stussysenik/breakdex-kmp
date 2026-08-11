# Proposal: analysis

> **Depends on: D2 (SwiftUI iOS shell, agreed), D10 (SKIE export, agreed), M3
> `media` (the media runtime + thumbnails the analysis surface reads). Native
> first — no Flutter parity baseline beyond the ancestor's platform-channel
> bridges, which this change makes first-class.**

## Why
A breaker learns a move by seeing it: a pose overlay that names the joints, a 3D
skeleton they can rotate to study the line, a side-by-side with their own capture.
The Flutter ancestor wires this through three platform channels (`VisionML`,
`Scene3D`, `NativeVideoPreview`) — functional but second-class, the UI thread
owns the glue, and the same capability can't reach Android/Web without rework.

This change makes move analysis a **first-class native seam** in the shared
core, surfaced the same way on every platform through one `AnalysisSeam`
interface, with the iOS actual backed by Apple Vision + Metal. The KMP bet pays
off here: what took three hand-rolled channels in Flutter becomes one typed seam
with exhaustive `Failure` handling and honest degradation where the hardware
is absent.

## What Changes
- **`AnalysisSeam` interface** (commonMain) — `detectPoses(frame): Result<List<Pose>, Failure>`,
  `segmentPerson(frame): Result<Mask, Failure>`, `loadSkeleton(): SkeletonModel`.
  One interface, per-platform actuals; web/Android actuals return
  `Failure.Unsupported` (visible degradation, never a fake overlay).
- **iOS actual** — Apple Vision (`VNDetectHumanBodyPoseRequest`, 17 joints) for
  live-camera pose at ~30fps; DeepLabV3 person segmentation; a Metal-backed
  skeleton renderer the SwiftUI shell hosts via `UIViewRepresentable`. Pose
  coordinates are normalized (0..1) and resolution-independent so the shell
  scales them to any preview frame.
- **Analysis state machine** — `Loading → Preview(PoseStream) → Frozen(Pose) → Comparing`,
  driven by the kernel's `Machine<S,E>`. The machine never touches AVFoundation
  or Vision directly; it consumes the seam and emits render intents.
- **Media interop** — analysis reads the same `MediaStore` thumbnails and video
  handles the drill/capture flows produce, so a move's analysis surface opens
  from its detail screen with zero new media pipeline.
- **Comparison surface** — overlay a reference pose (from a chosen move's video
  frame) on a live or recorded frame; the shell renders the delta as per-joint
  angular error. Pure presentation; the math lives behind the seam.

## Dependencies
- `kernel` (Machine runtime, Failure algebra, AnalysisSeam as a kernel-style seam).
- `media` (thumbnails + video frame handles to analyze).
- `shell` (the SwiftUI surface that hosts the camera preview + Metal view).

## Non-goals
- No training/inference of custom models (Apple Vision + a fixed skeleton only).
- No cloud/off-device analysis (all on-device, privacy-preserving).
- No Android/Web pose actual in v1 (they degrade honestly; a future change names one).
- No AR — a 2D overlay + rotatable 3D skeleton, not body-anchored AR.

## Success criteria
- A move detail screen can open "Analyze" and see a live 17-joint pose overlay
  tracking at ~30fps on iOS, driven entirely through `AnalysisSeam`.
- Rotating the 3D skeleton view does not drop the pose stream (rendering and
  detection are decoupled).
- On web/Android, opening Analysis shows an honest "not available on this
  surface" state — `Failure.Unsupported`, no crash, no fake overlay.
- A pose stream and the machine's `Preview` state stay in lockstep: freezing
  captures the current frame's poses exactly; returning to preview resumes the
  stream without a machine restart.
