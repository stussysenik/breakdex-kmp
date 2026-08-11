#!/usr/bin/env bash
# long-horizon.sh — the universal agentic mode for breakdex-kmp.
# Runs one bounded unit of work from tasks/status.json in a fresh context,
# below the 150k auto-compact ceiling, and resumes from tasks/night/handoff.md
# after compaction / wall-cap / crash. Disk is the only memory: the unit is
# resumable by a successor that never saw this conversation.
#
# Knobs (override via env):
#   MODEL            model id (default opencode-go/gpt-5.6-luna; use the best)
#   UNIT_BUDGET_USD  spend cap per unit (default 2.00)
#   MAX_MIN          wall-clock cap, minutes (default 45; kills at the wall)
set -u

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

MODEL="${MODEL:-opencode-go/gpt-5.6-luna}"
UNIT_BUDGET_USD="${UNIT_BUDGET_USD:-2.00}"
MAX_MIN="${MAX_MIN:-45}"

echo "═══ long-horizon: $(date -u +%FT%TZ) ═══"
echo "model=$MODEL budget=\$$UNIT_BUDGET_USD wall=${MAX_MIN}m"

# 1. Read machine state (never re-derive the ask).
echo "── status ──"
./status.sh 2>&1 | tail -20

HANDOFF="$ROOT/tasks/night/handoff.md"
if [[ -f "$HANDOFF" ]]; then
  echo "── handoff ──"
  tail -30 "$HANDOFF"
fi

cat <<'BRIEF'

── UNIT BRIEF ──
You are a Student session in the breakdex-kmp factory. Read tasks/status.json
and DOCS/FACTORY.md first. Run status.sh and confirm the board matches reality.
Then do exactly ONE unit from status.json.next: implement it, run its own gate,
tick the tasks.md box in the same commit, append one line to session.log, push
one entry to tasks/SESSION.json, update tasks/status.json, and write a NOTES.md
handoff naming the next task by number. Stop. Do not start the next unit.
Never commit or stage in an attended session. Context budget is 150k hard —
land at a checkbox, never mid-edit.
BRIEF
