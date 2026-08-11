# Factory — the operating manual

`CLAUDE.md` and `DOCS/BREAKDEX.mdx` are the **law** (what must be true). This
file is the **mechanism** — how the law is executed and how you verify it was.
Where they disagree, the law wins. Adapted from the valoric substrate
(`~/Desktop/valoric/DOCS/FACTORY.md`, read-only reference) for the KMP edition.

The factory's reason for existing: **a session's context is assumed lost at
auto-compact (~150k).** Disk is the only memory. Every verdict, refusal, and
lesson is written the same session; the next session re-reads it, never
re-derives it. A session is judged by whether its artifacts survive it.

## 1. The loop (one bounded slice per session)

1. Read `tasks/status.json` (machine state) and this file. Nothing else yet.
2. Run `status.sh` — confirm the board matches reality; if not, repair the
   records before building on them.
3. Pick the single next unit from `status.json.next`, honoring wave order and
   `blocked`. A unit = one openspec task, or one NOTES.md finding-resolve, never
   "a feature".
4. Do the work — the smallest precise change that lands the task's gate.
5. Verify with the task's own gate (the `Verify:` command in `tasks.md`), not
   the full suite. Cumulative is the expensive last check.
6. Record, in this order, with budget left:
   - tick the `tasks.md` box (`- [ ]` → `- [x]`) in the same commit as the work,
   - append one line to `session.log`,
   - push one entry to `SESSION.json` (machine log),
   - update `tasks/status.json` (wave/change/task/gates/next),
   - if a gate is new or changed, wire it into `verify.sh`.
7. Commit (one commit per unit; the user reviews and commits in attended
   sessions — Claude never commits/stages).
8. End. Do not start the next unit.

A unit that needs more than one context has been scoped wrong. Size the unit
to the budget, not the budget to the unit.

## 2. The four roles (never mixed in one session)

| Role | Writes | Reads |
|---|---|---|
| **Teacher** | ONE change under `openspec/changes/*/` (proposal + spec + tasks) | evidence, ancestor |
| **Student** | exactly one approved change's code + its tests | its spec only |
| **Scholar** | `DOCS/READINGS.md` (source + mechanism takeaway + spec-impact) | primary sources |
| **User** | promotes decisions to `agreed` in `DOCS/DECISIONS.md`; judges the face | review packets |

Teacher session = zero implementation code. Student session = if the spec is
ambiguous, write the question to that change's `NOTES.md` and stop — never
improvise around it.

## 3. The trace (every LOC answers "why do you exist?")

```
line of code
  → task in openspec/changes/<change>/tasks.md
    → requirement in openspec/changes/<change>/specs/<cap>/spec.md
      → proposal.md
        → DOCS/DECISIONS.md entry
          → DOCS/READINGS.md entry (where applicable)
            → source
```

A claim with no reachable source is a defect. Every commit's message body
carries enough of this chain that a future session reconstructs intent without
the diff (see `memory/commit-convention.md`).

## 4. The records (the provenance system)

| Record | Role | Derived? |
|---|---|---|
| `DOCS/BREAKDEX.mdx` | what/why (single source of truth) | no |
| `DOCS/DECISIONS.md` | who decided what at what confidence | no |
| `DOCS/READINGS.md` | evidence | no |
| `openspec/changes/*/` | what gets built (proposal/spec/tasks/NOTES) | no |
| `tasks/status.json` | where the build stands (machine RAM) | no |
| `SESSION.json` | append-only machine log | no |
| `session.log` | append-only narrative log | no |
| `README.md` live regions | board rendering | **derived from status.json** |

**The ledger rule:** a `tasks.md` box is a claim. Grep the identifier the task's
gate names before building on a box you didn't watch print. `0` means the box
is fiction — un-tick it with evidence inline. Tick in the same commit as the
work; never tick ahead.

## 5. Gates

A gate is a **script that exits non-zero**, not a sentence saying "done".
Honesty rules:
1. A gate that only passes because a sentence exists is defective.
2. A gate prints what it did **NOT** prove — a green gate beside an honest
   `NOT PROVEN:` line is worth more than one that implies more than it tested.
3. No visual gate is ever self-certified (the user drives browser/device
   review in a dedicated session; Claude never self-certifies the face).

`verify.sh` runs the cumulative suite; each subsystem adds its own
`verify_*.sh`. Every gate prints `NOT PROVEN:` for what it did not test.

## 6. Context budget — the loss function

`L = (tokens × attempts) / units_landed_green`. Lower is better.
`units_landed_green` is the only term nothing may self-report: the gate must
have printed exit 0 this session **and** the `tasks.md` box ticked.

Discipline:
- **Land at a checkbox, never mid-edit.** A unit ends with the box ticked,
  NOTES.md handoff written, status.json updated, one session.log line — in that
  order, with budget left.
- **The handoff is the deliverable when the wall is near.** At ~70% of the
  ceiling (~105k), stop opening new files: finish the proof, write the records,
  name the next task by number in NOTES.md.
- **A NOTES.md handoff names the next task, its file, and any question it
  inherits.** "Next: task 4" with no pointer is not a handoff.
- **Read in slices** — `Read` with `offset`/`limit`; grep to locate, read ~40
  lines, move on. Filter every command output through `tail`/`head` before it
  hits context.
- **Verify cheap first** — run the ONE unit test for the file you touched
  before the full cumulative gate.
- Hard stops: ~40 tool calls or ~15 files opened per iteration.

## 7. Long-horizon batching (auto-compact resilience)

Every unit is **resumable from disk alone** — a successor that never saw the
conversation reads `tasks/status.json` and continues. If that is not true after
the record step, the step is incomplete.

- A dirty tree at iteration start is not yours: a killed unit may leave edits
  uncommitted. Adopt it — finish to a gate and commit, or revert by path and
  say so in `session.log`. Never build a second unit on top.
- `long-horizon.sh` runs one fresh-context unit below the 150k ceiling and
  resumes from `tasks/night/handoff.md` after compaction/wall-cap/crash.
- `night.sh` is the unattended overnight runner (one phase per fresh context,
  wall-cap killed, settle-prove gated so it never writes on a live tree).
- The settle-probe gate (`tasks/night/settle-probe.sh`): snapshot tracked-dirty
  + mtimes, wait, re-snapshot. Exit 2 (`LIVE_WRITER`) → stop. Enforces: no job
  writes a byte on an unprobed tree.

## 8. Semantic release

Commits carry conventional prefixes (`feat:`, `fix:`, `chore:`,
`refactor:`, `docs:`, `test:`) so release tooling versions automatically.
Messages are 3–5× longer than the terse default — the leading line summarizes
the what, the body carries the why / the mechanism / what it unlocks. See
`memory/commit-convention.md`.
