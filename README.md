# Breakdex KMP

A pocket video database for dance moves — capture, connect, review, and track.
Kotlin Multiplatform edition: one shared core, three thin shells (Android, iOS,
Web), one common backend shared with the shipping Flutter app.

- **Start here:** `DOCS/BREAKDEX.mdx` — thesis, atom model, architecture,
  roadmap, falsifiers.
- **Decisions:** `DOCS/DECISIONS.md` — only the user promotes to `agreed`.
- **Specs:** `openspec/changes/` — one change per subsystem, waves M1–M6:
  `contract` + `kernel` → `store` + `sync` → `library` + `capture` + `media` →
  `drill` → `progress` + `graph` → `shell`.
- **Working agreement:** `CLAUDE.md`.

Nothing is implemented yet: every change awaits user approval before a student
session builds it.
