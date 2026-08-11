#!/usr/bin/env bash
# settle-probe.sh — refuse to write on a live tree.
# Snapshot tracked-dirty + mtimes, wait N seconds, re-snapshot. A parallel
# session (another agent, a build, a git operation) that writes during the
# window means we would be reasoning over / writing on a moving target.
#
# Exit 0 = SETTLED  (safe to proceed)
# Exit 2 = LIVE_WRITER (stop — do not spend tokens re-deriving what bash shows)
# Exit 3 = CLEAN      (no tracked changes at all)
set -u

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WAIT="${1:-30}"

cd "$ROOT/.."

snapshot() {
  # tracked-dirty paths + the max mtime of any tracked file, in one pass
  git status --porcelain=v1 2>/dev/null
  git ls-files | xargs -I{} stat -f '%m %N' {} 2>/dev/null | sort -rn | head -1
}

SNAP1="$(snapshot)"
sleep "$WAIT"
SNAP2="$(snapshot)"

if [[ -z "$SNAP1" && -z "$SNAP2" ]]; then
  echo "settle-probe: CLEAN (no tracked changes)"
  exit 3
fi

if [[ "$SNAP1" != "$SNAP2" ]]; then
  echo "settle-probe: LIVE_WRITER — tree changed during the ${WAIT}s probe window" >&2
  exit 2
fi

echo "settle-probe: SETTLED (unchanged across ${WAIT}s)"
exit 0
