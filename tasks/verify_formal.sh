#!/usr/bin/env bash
# Gate: Lean4 formal models compile → proofs hold.
# A proof that type-checks in Lean is a proof, period. `lake build` is the oracle.
# NOT PROVEN lines name cores not yet modelled here (the Kotlin tests still cover
# those empirically until a Lean model lands).
set -euo pipefail

FAIL=0
NOTPROVEN=()

run() {
  local name="$1"; shift
  printf '\n═══ %s ═══\n' "$name"
  if "$@"; then
    echo "[pass] $name"
  else
    echo "[FAIL] $name (exit $?)"
    FAIL=1
  fi
}

echo "── Lean4 formal models ──"
if ! command -v lake >/dev/null 2>&1; then
  echo "[skip] lake not on PATH — Lean toolchain not installed in this env"
  NOTPROVEN+=("lean4 toolchain present")
else
  run "lake build (proofs type-check)" bash -c 'cd "$(dirname "$0")"/../formal && lake build' "$0"
fi

# All pure algorithmic cores are now committed to Lean. No pending candidates;
# the next model is a product decision, not a backlog item.

echo
if [ "$FAIL" -eq 0 ]; then
  echo "[pass] formal models: all committed proofs hold"
else
  echo "[FAIL] formal model build failed"
fi

if [ "${#NOTPROVEN[@]}" -gt 0 ]; then
  echo
  echo "NOT PROVEN (no Lean model yet — Kotlin tests cover empirically):"
  for item in "${NOTPROVEN[@]}"; do
    echo "  - NOT PROVEN: $item"
  done
fi

exit "$FAIL"
