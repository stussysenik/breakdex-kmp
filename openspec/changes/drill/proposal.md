# Proposal: drill

> **Depends on: I4 (agreed), D5 (FSRS parity, proposed), `store`, `sync`. M4.**

## Why
The drill loop is why moves stay in the body, not the camera roll. FSRS drives
it; parity with the ancestor's scheduler is non-negotiable because both clients
feed one server-derived ledger. The loop also carries the app's two personas:
Anki mode (flashcard drill) and Party mode (shake randomizer, the fresh-install
default).

## What Changes
- **FSRS engine (common)** — Kotlin FSRS matching ancestor `fsrs 2.0.1`
  behavior, gate-verified against golden vectors exported from the Flutter test
  suite. Grades AGAIN/HARD/GOOD/EASY; user-tunable global settings (retention,
  max interval, fuzz, learning/relearning steps) with ancestor defaults and
  clamps (retention ∈ [0.70, 0.97]); strictly non-destructive parameter edits.
- **Review loop** — deck-based and state-based launchers (due-now counts by
  visible state; cardless entities count as New), reveal-first single-card
  session, rating commit → local card update + `reviews-append`, committed
  result drives visible learning state, session refresh preserves the current
  card, completion surface.
- **Decks** — smart (JSON criteria: categories / fsrsStates / dueOnly) and
  manual, optional sessionSize.
- **Party mode** — shake → accelerating slot-machine cycle (60→260ms) → reveal;
  move and combo variants; the `/review` entry routes by AppMode.
- **Battle mode** — timed drill (Easy 90s / Medium 60s / Hard 30s), phases
  intro → active → results, streaks and counts persisted to battle_results.
- **Reminders (D9)** — one daily local notification when due-count > 0, via the
  Notifier seam; off until the user opts in.

## Dependencies
- Golden vectors exported from the ancestor repo (a scripted, re-runnable
  export — filed in NOTES.md if the ancestor needs a tiny test-only script).

## Non-goals
- No custom scheduler experiments; FSRS as pinned.
- No per-deck parameter overrides (global settings only, ancestor parity).
- No push notifications — local only.

## Success criteria
- Parity gate: for every golden vector (card state + rating sequence →
  scheduled intervals/due dates), the Kotlin engine reproduces the ancestor's
  output exactly (dates to the second under an injected clock).
- Review-loop scenarios green, including cardless-counts-as-New and
  committed-result-drives-state.
- A full offline drill session syncs later into a ledger identical to having
  been online (order preserved per entity).
