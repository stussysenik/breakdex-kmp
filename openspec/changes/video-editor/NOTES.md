# NOTES: video-editor

Findings, constraints, and questions surfaced while authoring `video-editor`.
Per the working agreement: ambiguity goes here, never improvised around in code.

---

## F1 — Scope matched to the ancestor, deliberately (2026-08-10)

**Finding.** The ancestor's editor is single-clip trim / rotate / speed / crop
with an async export — no multi-track, no overlays, no text, no audio mix. The
`capture` proposal explicitly defers "the ancestor's full editor" and keeps
trim-only in the add flow.

**Consequence.** This change matches the ancestor's editor scope exactly and
does not expand it. Multi-track/overlay/text/audio editing is a post-M6
enhancement that would need its own change — the seam is single-clip by design
but does not preclude a richer composition type later.

**Not proven.** That single-clip is the right long-term boundary — this is a
product call, recorded so a future "add text overlay" request knows it was a
deliberate scope line, not an oversight.

---

## F2 — Drift-free trim is the one behavior that must exceed the ancestor (2026-08-10)

**Finding.** The ancestor's `applyTrimHandleDrag` snaps to a quantum on every
delta, which the test suite itself proves accumulates leftward drift over many
small drifts (`video_editor_test.dart`, "Drift regression" group). This is a real
UX defect: handles creep left the more finely a user scrubs.

**Consequence.** The spec mandates `applyRawDrag` (exact FP accumulation, clamp
only at bounds) with snapping applied once at resolution. Task 1.2 includes a
regression test that proves the old behavior drifted and the new one doesn't —
this is the one place the KMP version is required to be *better* than the
ancestor on day one, not just parity.

**Watch.** Floating-point epsilon in the regression test must be tight enough
to catch a reintroduced snap-per-delta (1e-10 is the ancestor's own bar). If a
future edit loosens it, the drift bug returns silently.

---

## F3 — ExportProgress replaces a stringly-typed phase (2026-08-10)

**Finding.** The ancestor models export phase as a raw `String` (`'initializing'`,
`'encoding_stalled'`, `'done'`, …) with a `displayText` switch that has an
`'unknown'` fallback. A typo'd phase string silently falls through to
"Processing...".

**Consequence.** The spec makes `ExportProgress` a sealed type so the compiler
exhausts phases and `done` is terminal by construction. The shell can't render
a phase the seam never emitted. This is the same exhaustive-Failure discipline
the kernel already applies, applied to a UI state machine.

**Not proven.** That the six named phases cover every AVFoundation export path —
the sealed `unknown` case is the honest escape hatch for an unanticipated
platform state, and the shell renders it as a generic "Processing..." rather
than crashing.
