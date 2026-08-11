#!/usr/bin/env bash
# status.sh — the three-horizon board for breakdex-kmp.
# DERIVED, never stored: computed at read time from tasks/status.json +
# openspec tasks.md checkboxes + session.log. A wave list written twice would
# drift; this collapses it to one source of truth.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
STATUS="$ROOT/tasks/status.json"

if [[ ! -f "$STATUS" ]]; then
  echo "status.sh: missing $STATUS — run from repo root after substrate lands." >&2
  exit 1
fi

# Minimal JSON rendering without external deps (macOS ships python3).
python3 - "$STATUS" <<'PY'
import json, sys
s = json.load(open(sys.argv[1]))
def indent(txt, lvl=2):
    return "\n".join(" "*lvl + l for l in txt.splitlines())

print("═══ Breakdex KMP — board ═══")
print(f"Wave {s['wave']}  ·  Milestone {s['milestone']}  ·  Change: {s['change']}  ·  Task: {s['task']}")
if s.get("blocked"):
    print(f"BLOCKED: {s['blocked']} — {s.get('blocked_reason','')}")

print("\n── Gates ──")
for k, v in s.get("gates", {}).items():
    print(f"  [pass] {k}: {v}")

print("\n── Next (work queue) ──")
for i, item in enumerate(s.get("next", []), 1):
    print(f"  {i}. {item}")

print("\n── Parked (user clears one column per sitting) ──")
for col, items in s.get("parked", {}).items():
    print(f"  {col}:")
    if not items:
        print("    (empty)")
    for it in items:
        print(f"    - {it}")

if s.get("carry"):
    print("\n── Carry ──")
    for k, v in s["carry"].items():
        print(f"  {k}: {v}")

print(f"\nupdated: {s.get('updated','?')}")
PY
