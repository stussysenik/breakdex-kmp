#!/usr/bin/env bash
# verify_sync.sh — the M2 sync-engine gate (sync tasks.md 3.1).
#
# Proves the sync engine cores that are testable headlessly against the
# in-memory oracle pair (ProgrammableSyncBackend + FakeSyncStore — no DB, no
# network), per sync NOTES.md D1:
#   - engine suite     (SyncEngineTest: outbound spool, inbound LWW + dirty-guard,
#                       review-append routing, cursor/rollback/cold-start, the
#                       status machine — tasks 2.1–2.5)
#   - codec suite      (SyncCodecRoundTripTest: every entity codec is a lossless,
#                       byte-conformant round-trip vs. the Flutter golden payloads
#                       — the contract's client-agnostic guarantee)
#   - fake-backend     (FakeSyncBackendTest: the fake enforces the contract
#                       scenarios the engine depends on — task 1.1)
#
# All of these are pure commonMain and run on the iosSimulatorArm64 target. The
# engine is entity-agnostic over its two seams, so these tests prove the engine
# logic directly without a real backend.
#
# A green gate beside an honest NOT PROVEN list is worth more than a gate that
# implies more than it tested. Exit non-zero on a proven violation.
#
# NOT PROVEN until a live Appwrite deployment is reachable:
#   - 1.2 Appwrite adapter: request bodies byte-match fixture pushes; realtime
#     subscribe (the engine polls; the shell wires realtime later).
set -u

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

FAIL=0
NOTPROVEN=()
pass() { echo "  [pass] $1"; }
violation() {
  echo "  [FAIL] $1"
  echo "$2"
  FAIL=1
}

# Runs a sync test class on iosSimulatorArm64. The --tests filter takes a
# fully-qualified class name; Gradle runs exactly that class.
run_suite() {
  local label="$1" class="$2"
  if ./gradlew :shared:iosSimulatorArm64Test --tests "$class" --console=plain >/tmp/"$class.log" 2>&1; then
    pass "$label"
  else
    violation "$label — see /tmp/$class.log" "$(tail -25 /tmp/$class.log | sed 's/^/      /')"
    FAIL=1
  fi
}

echo "═══ sync-engine gate ═══"

echo "── A. engine suite (outbound, inbound LWW, review-append, cursor, status) ──"
run_suite "engine (2.1–2.5)" "com.breakdex.shared.sync.SyncEngineTest"

echo "── B. codec suite (lossless, byte-conformant vs. Flutter golden payloads) ──"
run_suite "codec (contract conformance)" "com.breakdex.shared.sync.SyncCodecRoundTripTest"

echo "── C. fake-backend suite (contract scenarios the engine depends on) ──"
run_suite "fake-backend (1.1)" "com.breakdex.shared.sync.FakeSyncBackendTest"

# ── D. NOT PROVEN — live-backend-bound until an Appwrite deployment is reachable ──
echo "── D. live-backend-bound (NOT PROVEN until Appwrite) ──"
NOTPROVEN+=("1.2 Appwrite adapter — request bodies byte-match fixture pushes; needs a running Appwrite deployment (none reachable in this env)")
NOTPROVEN+=("1.2 realtime subscribe — engine polls; the shell wires realtime later (NOT PROVEN in CI)")

# ── Report ──────────────────────────────────────────────────────────────────
echo ""
if (( FAIL )); then
  echo "sync-engine gate: FAIL"
else
  echo "sync-engine gate: PASS (bounded by the NOT PROVEN list below)"
fi

if (( ${#NOTPROVEN[@]} > 0 )); then
  echo ""
  echo "── NOT PROVEN ──"
  for line in "${NOTPROVEN[@]}"; do
    echo "  NOT PROVEN: $line"
  done
fi

exit $FAIL
