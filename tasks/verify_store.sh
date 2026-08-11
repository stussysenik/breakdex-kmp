#!/usr/bin/env bash
# verify_store.sh — the M2 store gate (tasks.md 3.1).
#
# Proves the store's load-bearing invariants:
#   (a) the schema + domain + codec layers are green on the headlessly-runnable
#       target (iosSimulatorArm64) — this is where tests actually execute.
#   (b) the per-platform in-memory DB driver actuals compile on android/native/
#       wasm, so a future headless run anywhere is a one-line enable, not a
#       port. native's driver is the one in (a); android/wasm drivers compile
#       but cannot run headlessly (device / browser+OPFS needed) — NOT PROVEN.
#   (c) the codec conformance suite is real, not vacuously passing: a seeded
#       drift in a fixture goes RED, reverting it goes GREEN again (red/green
#       meta-test).
#
# Every NOT PROVEN line is printed honestly. Exit non-zero on a proven
# violation. Never claims more than it tested.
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

echo "═══ store gate ═══"

# ── Gate A: store test suite on the headless target ─────────────────────────
# iosSimulatorArm64 is the only target whose DB driver runs headlessly, so it
# is where schema/domain/codec tests actually execute.
echo "── A. store tests (iosSimulatorArm64) ──"
if ./gradlew :shared:iosSimulatorArm64Test --console=plain >/tmp/store_tests.log 2>&1; then
  pass ":shared:iosSimulatorArm64Test green"
else
  echo "  [FAIL] :shared:iosSimulatorArm64Test (see /tmp/store_tests.log)"
  tail -25 /tmp/store_tests.log | sed 's/^/      /'
  FAIL=1
fi

# ── Gate B: per-platform DB drivers compile ─────────────────────────────────
# native driver (iosTest) is exercised by Gate A. Here we confirm the android
# and wasm driver actuals at least compile in their respective test sourcesets.
echo "── B. android DB driver compiles ──"
# Under Kotlin 1.9+'s Android Source Set Layout v2 the `androidTest` source set
# is named `androidUnitTest`, compiled by `compileDebugUnitTestSources` (the old
# `compileDebugAndroidTestSources` task now compiles on-device instrumented tests).
if ./gradlew :shared:compileDebugUnitTestSources --console=plain >/tmp/store_android.log 2>&1; then
  pass "androidUnitTest DB driver compiles"
else
  echo "  [FAIL] androidUnitTest driver (see /tmp/store_android.log)"
  tail -25 /tmp/store_android.log | sed 's/^/      /'
  FAIL=1
fi

echo "── C. wasm DB driver compiles ──"
if ./gradlew :shared:wasmJsTestClasses --console=plain >/tmp/store_wasm.log 2>&1; then
  pass "wasmJsTest DB driver compiles"
else
  echo "  [FAIL] wasmJsTest driver (see /tmp/store_wasm.log)"
  tail -25 /tmp/store_wasm.log | sed 's/^/      /'
  FAIL=1
fi

# ── Gate D: red/green seeded codec drift ─────────────────────────────────────
# Prove the codec suite is real by seeding a deliberate error into one fixture
# and confirming the suite goes RED. Reverting the seed must restore GREEN.
# The mutation is local and reverted unconditionally via the trap below, so the
# working tree is left clean regardless of pass/fail.
echo "── D. codec drift is caught (red/green) ──"
CODEC="shared/src/commonTest/kotlin/com/breakdex/shared/sync/SyncCodecRoundTripTest.kt"
# Drift: flip the expected contentHash in the payload-conformance maps from the
# correct "deadbeef" to a wrong value. contentHash is the contract's integrity
# guarantee, so it is the most representative field to drift. The token
# `"contentHash" to "deadbeef"` appears in both the move and combo payload maps
# (SyncCodecRoundTripTest.kt); seeding both is fine — both go red, both revert.
# The embedded double-quotes are escaped for the double-quoted sed expression.
DRIFT_FROM='\"contentHash\" to \"deadbeef\"'
DRIFT_TO='\"contentHash\" to \"deadbeef_SEED\"'
restore_codec() { sed -i '' "s/${DRIFT_TO}/${DRIFT_FROM}/" "$CODEC" 2>/dev/null; }
# shellcheck disable=SC2154
trap 'restore_codec' EXIT
# Apply the drift in-place.
sed -i '' "s/${DRIFT_FROM}/${DRIFT_TO}/" "$CODEC"
# The exact token swap above is positional; assert the drift actually landed so
# a no-op edit can't fake a green meta-test.
if grep -q "$DRIFT_TO" "$CODEC"; then
  if ./gradlew :shared:iosSimulatorArm64Test --console=plain >/tmp/store_drift.log 2>&1; then
    echo "  [FAIL] seeded codec drift did NOT fail the suite (test may be vacuous)"
    FAIL=1
  else
    pass "seeded codec drift correctly went RED"
  fi
else
  echo "  [FAIL] codec drift seed did not land — fixture changed; fix the gate token"
  FAIL=1
fi
# Revert the drift; the trap also restores on exit (belt and suspenders).
restore_codec
trap - EXIT
# Confirm the revert restored green.
if grep -q "$DRIFT_TO" "$CODEC"; then
  echo "  [FAIL] codec drift revert failed — working tree left dirty"
  FAIL=1
elif ./gradlew :shared:iosSimulatorArm64Test --console=plain >/tmp/store_green.log 2>&1; then
  pass "reverted codec suite is GREEN again"
else
  echo "  [FAIL] suite did not return to green after revert (see /tmp/store_green.log)"
  tail -25 /tmp/store_green.log | sed 's/^/      /'
  FAIL=1
fi

# ── Report ──────────────────────────────────────────────────────────────────
echo ""
if (( FAIL )); then
  echo "store gate: FAIL"
else
  echo "store gate: PASS (bounded by the NOT PROVEN list below)"
fi

# ── NOT PROVEN ──────────────────────────────────────────────────────────────
# android/wasm drivers compile (Gate B/C) but cannot execute tests headlessly:
# android needs a device/emulator (connectedAndroidTest), wasm needs a browser
# with OPFS (wasmJsBrowserTest). Both are compile-only here. OPFS persistence
# itself is untested until a real web shell ships.
NOTPROVEN+=("android store tests run headlessly — needs device/emulator (connectedAndroidTest)")
NOTPROVEN+=("wasm store tests run headlessly — needs browser + OPFS (wasmJsBrowserTest)")
NOTPROVEN+=("OPFS persistence semantics — deferred until web shell lands")
NOTPROVEN+=("schema round-trip gate against golden vectors from Flutter ancestor")
NOTPROVEN+=("cross-client identity test (two clients, same record)")
NOTPROVEN+=("invariants under property test (journal append-only, achievement forward-only)")

if (( ${#NOTPROVEN[@]} > 0 )); then
  echo ""
  echo "── NOT PROVEN ──"
  for line in "${NOTPROVEN[@]}"; do
    echo "  NOT PROVEN: $line"
  done
fi

exit $FAIL
