#!/usr/bin/env bash
# verify_kernel.sh — the M1 kernel gate (tasks.md 4.3).
#
# Proves the kernel's two load-bearing invariants:
#   (a) commonMain domain code never touches the system clock or Compose
#       directly — time comes only through AppClock, UI lives in shells. This
#       is what makes domain logic deterministic and platform-independent.
#   (b) shells (when they exist) import only seam interfaces, never domain
#       types — the dependency arrow points inward, never out of shared.
#
# It also runs the shared test suite and prints every NOT PROVEN line honestly.
# A green gate beside an honest NOT PROVEN list is worth more than a gate that
# implies more than it tested. Exit non-zero on a proven violation.
#
# Red/green: seed a violation (e.g. `import androidx.compose.ui.text` in a
# commonMain file, or `Instant.now()` outside AppClock.kt) → gate goes red;
# revert → green again.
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

echo "═══ kernel gate ═══"

# ── Gate A: commonMain purity ───────────────────────────────────────────────
# No direct system-clock call in commonMain outside the AppClock expect
# declaration. The real clock lives behind systemClock() (expect/actual in
# platform sourcesets); commonMain must not call Clock.System / Instant.now().
echo "── A. no system-clock in commonMain domain ──"
CLOCK_HITS=$(grep -rn --include=*.kt \
  -e "Clock\.System" -e "Instant\.now()" \
  shared/src/commonMain \
  | grep -v "AppClock.kt" \
  || true)
if [ -n "$CLOCK_HITS" ]; then
  violation "direct system-clock call in commonMain domain" "$CLOCK_HITS"
else
  pass "no Clock.System / Instant.now() outside AppClock.kt"
fi

# No Compose import anywhere in commonMain — UI is a shell concern.
echo "── B. no Compose import in commonMain ──"
COMPOSE_HITS=$(grep -rn --include=*.kt -e "import androidx.compose" \
  shared/src/commonMain || true)
if [ -n "$COMPOSE_HITS" ]; then
  violation "Compose import leaked into commonMain" "$COMPOSE_HITS"
else
  pass "no Compose import in commonMain"
fi

# ── Gate C: shells import only seams, never domain types ────────────────────
# Shells are deferred (see kernel NOTES.md F2): androidApp/ and webApp/ build
# nothing yet, iosApp/ is an Xcode project created by kernel 4.2. With no
# shells there is nothing to check — a vacuously-passing gate would lie, so
# this is NOT PROVEN until a shell exists.
echo "── C. shells import only seams ──"
SHELL_DIR=""
for d in androidApp webApp; do
  [[ -d "$d" ]] && SHELL_DIR="$d" && break
done
if [[ -n "$SHELL_DIR" ]]; then
  # Domain types a shell must NOT import directly. Seam interfaces (FsPaths,
  # MediaStore, ShakeSensor, ShareSheet, SecureStore, Notifier) are allowed.
  DOMAIN_HITS=$(grep -rn --include=*.kt \
    -e "import com.breakdex.shared.Failure" \
    -e "import com.breakdex.shared.Outcome" \
    -e "import com.breakdex.shared.Machine" \
    -e "import com.breakdex.shared.CounterMachine" \
    -e "import com.breakdex.shared.CounterState" \
    -e "import com.breakdex.shared.CounterEvent" \
    -e "import com.breakdex.shared.Step" \
    -e "import com.breakdex.shared.Effect" \
    -e "import com.breakdex.shared.AppClock" \
    -e "import com.breakdex.shared.CanonicalJson" \
    "$SHELL_DIR" 2>/dev/null || true)
  if [ -n "$DOMAIN_HITS" ]; then
    violation "domain type imported in $SHELL_DIR" "$DOMAIN_HITS"
  else
    pass "$SHELL_DIR imports only seams"
  fi
  NOTPROVEN+=("shell domain-import gate covers only $SHELL_DIR (other shells absent)")
else
  echo "  (no shell dirs — deferred per kernel NOTES.md F2)"
  NOTPROVEN+=("shell domain-import gate — no shells exist yet (deferred)")
fi

# Swift-side domain vocabulary in iosApp/ is likewise uncheckable until the
# Xcode project exists (kernel 4.2).
NOTPROVEN+=("no Swift domain vocabulary in iosApp/ — iosApp not created yet")

# ── Gate D: shared test suite ───────────────────────────────────────────────
echo "── D. shared test suite ──"
if ./gradlew :shared:allTests --console=plain >/tmp/kern_tests.log 2>&1; then
  pass ":shared:allTests green"
else
  echo "  [FAIL] :shared:allTests (see /tmp/kern_tests.log)"
  tail -20 /tmp/kern_tests.log | sed 's/^/      /'
  FAIL=1
fi

# ── Report ──────────────────────────────────────────────────────────────────
echo ""
if (( FAIL )); then
  echo "kernel gate: FAIL"
else
  echo "kernel gate: PASS (bounded by the NOT PROVEN list below)"
fi

if (( ${#NOTPROVEN[@]} > 0 )); then
  echo ""
  echo "── NOT PROVEN ──"
  for line in "${NOTPROVEN[@]}"; do
    echo "  NOT PROVEN: $line"
  done
fi

exit $FAIL
