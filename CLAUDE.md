# Breakdex KMP — Working Agreement

## Session Start (mandatory)
- **Read `DOCS/BREAKDEX.mdx` first** — the single live source of truth: thesis, atom
  model, inherited canon, architecture, roadmap, falsifiers, open gates. Never make
  the user re-say direction.
- Then review `DOCS/DECISIONS.md` statuses before proposing anything. Only the user
  promotes a decision to `agreed`.
- The Flutter ancestor at `/Users/s3nik/Desktop/breakdex-flutter` is **reference,
  read-only**. Its product behavior is the parity baseline; its code is never copied.

## Spec-Driven Workflow
One product = many specs. Each subsystem gets exactly one change. Specs are the
source of truth — the codebase is a projection of them.

- **Teacher session** — brainstorm → converge → author one change (proposal, spec,
  tasks). Zero implementation code.
- **Student session** — implement exactly one approved change. If the spec is
  ambiguous, write the question to that change's `NOTES.md` and stop — never
  improvise around it.
- A spec must be self-contained: implementable by a model that never saw the
  originating conversation. Ambiguity in a spec is a bug in the spec — fix it there,
  never patch around it in code.
- Only user-approved changes may be implemented. Only the user approves.

## The Co-existence Law (this repo's prime constraint)
The backend is shared with the Flutter app and any future client. Therefore:
- **The backend must never know which client wrote a record.** All clients speak the
  pinned protocol in `openspec/changes/contract/` — same envelope, same payload
  schemas, same idempotency (`clientOpId`), same LWW semantics.
- Protocol changes are additive-only and land in `contract` first; no client ships a
  payload shape the contract does not name.
- `fsrsCards` are derived server-side and never pushed by any client. `reviewEvents`
  are append-only from every client.
- Video bytes never flow through the sync contract — pointers + content hash only.

## Decision Model
Claude decides, user vetoes — **for process only** (tooling, sequencing, build
mechanics), one line per decision + one-line why. Creative and one-way-door
decisions always gate on user review. Every non-trivial decision lands in
`DOCS/DECISIONS.md` with status `proposed | contested | agreed`, holder, and a
confidence 0–1.

## Build Law
- Kotlin computes, `sh` orchestrates. No third language in this repo.
- Shared logic lives in `commonMain`; a platform sourceset may hold only the seam
  an expect/actual names. If a file in a platform sourceset knows what a "move"
  is beyond the seam, it is misplaced.
- Gates are scripts that exit non-zero, not sentences. Gates print what they did
  **not** prove (`NOT PROVEN:` lines). FSRS parity is gate-verified against golden
  vectors from the Flutter ancestor, never assumed.
- Claude never commits or stages files in an attended session.

## Communication
Default reply ~5 sentences: what happened, why, what's open. Answer first, act
second.
