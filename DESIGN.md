# Breakdex — Design Reference (KMP)

The visual surface **is** the product. Breakdex is a video-first practice
system for breaking: capture a move or combo, organize it, rehearse it on an
FSRS schedule, read back performance, and return to the next action with
minimal friction. The user experiences every one of these through what they
**see and touch** — a move card playing its clip, a combo building beat by
beat, a progress ring closing, a graph of connected moves. Backend logic that
never surfaces in a functional interface has delivered zero value.

This file is the visual/UX source of truth for the KMP shells. Product truth
lives in `DOCS/BREAKDEX.mdx`; protocol truth in `openspec/changes/contract/`.
This file is only the design layer on top.

## Visual priority law

For every feature, deliver in this order:

1. **Functional visual first.** A real, interactive surface the user can see
   and operate — even if wired to fixtures or a single happy path. The visual
   is the first deliverable, not a polish pass.
2. **Honest states.** Empty, loading, error, and partial states are designed
   and built, not stubbed. A screen that only works with data in it is a demo.
3. **Logic behind the surface.** The model, sync, scheduling, and durability
   that make the visual truthful.

A feature is done when the user can see and act on it — not when the model
layer passes tests in the dark.

## Honest surfaces over fake success

- Empty states are designed screens, not "add your first move" banners over a
  broken list.
- Loading states show real progress, not infinite spinners.
- Errors explain what happened and what to do next.
- Ghost placeholders over fake successes. A screen that lies about its state is
  a defect, not a design.

## Parity baseline

The Flutter ancestor at `/Users/s3nik/Desktop/breakdex-flutter` is the visual
and behavioral spec. Its screens, flows, motion, and media handling are the
parity baseline until this file overrides them. Match its product behavior
first; diverge only with a reason recorded in `DOCS/DECISIONS.md`.

## The four practice surfaces

Every screen maps to one stage of the practice loop. Each is a control, a
response, and a latency — a description missing any of the three is plumbing.

- **Library / Arsenal** — browse the move collection; each card previews its
  clip. Fast scan, honest counts, clear what's due.
- **Capture** — add a move or combo from source media. Minimal friction;
  beats/counts are pre-planned metadata, not a typing chore.
- **Drill / Review** — the FSRS loop. Show the move, capture the grade, show
  the next due item. Interval/stability read back visibly.
- **Progress / Graph** — stats, aura, the discovery graph of connected moves.
  The reward surface; it should feel like momentum.

## Shells — three surfaces, one product

The shared core is identical; the shells are thin. Each uses its platform's
native media and navigation idioms — no emulated platforms.

- **Android** — Compose. Material 3, predictive back, native video.
- **iOS** — SwiftUI over the shared core (D2). AVKit for playback/scrubbing;
  native feel by construction.
- **Web** — per D6 (user-gated). Read-first mirror if offline is unworkable;
  never fake offline.

Design tokens (type, color, spacing, motion) are shared as data where the
platform allows; the shell renders them natively.

## Visual language (placeholder — refine with `colorize`/`typeset`)

- **Video-first.** Clips are the hero asset; chrome gets out of the way.
- **Dense, scannable.** A breaker under fatigue needs the next action in one
  glance — large tap targets, high contrast, no decorative fat.
- **Tactile.** Cards, grades, and transitions carry weight. Motion serves the
  practice loop (a card that plays on hover, a combo that builds beat-by-beat, a
  review grade that lands, a progress ring that fills). Purposeful, never
  decorative — reach for `animate` / `design-motion-principles` before adding
  motion; if it doesn't serve the loop, it doesn't move.
- **Accessible by default.** Minimum 4.5:1 text contrast, 44pt targets, reduced-
  media respect, semantic structure. `audit` and `jsx-a11y` are gates, not
  polish.

## What this file is not

Not a component spec (those live in specs under `openspec/`), not a roadmap
(`DOCS/BREAKDEX.mdx` §6), not a decision ledger (`DOCS/DECISIONS.md`). When a
design decision is made, record the *choice* here and the *why* in DECISIONS.
