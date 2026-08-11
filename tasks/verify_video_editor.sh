#!/usr/bin/env bash
# verify_video_editor.sh — the M3 video-editor gate (tasks.md 5.1).
#
# Proves the video-editor cores that are testable headlessly:
#   - trim-math suite   (VideoEditorTest: Composition sealed type + drift-free
#                        trim accumulation, the one behavior that must exceed
#                        the ancestor — tasks 1.1, 1.2)
#   - viewport suite    (ViewportTest: cover-scale + transform clamp + normalized
#                        crop rect — task 2.1)
#   - export-machine    (ExportProgressTest: exhaustive phase text, terminal done
#                        — task 3.1)
#   - seam suite        (VideoEditorSeamTest: additive export, button guard,
#                        double-tap — task 3.2)
#   - playback suite    (PlaybackPositionTest: trim-clamped + throttled +
#                        tolerance-gated playhead — task 3.3)
#
# All of these are pure commonMain and run on the iosSimulatorArm64 target
# (the cheapest executing target that still exercises the real expect/actual
# seam bodies). The android + wasmJs actuals are verified by the platform
# degradation test (VideoEditorSeamDegradationTest).
#
# A green gate beside an honest NOT PROVEN list is worth more than a gate that
# implies more than it tested. Exit non-zero on a proven violation.
#
# NOT PROVEN until a shell ships a real AVFoundation actual on a device:
#   - 4.1 iOS AVFoundation actual: real export on device writes a hash-verified
#     asset; rotation/speed/crop render through the platform pipeline.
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

# Runs a video-editor test class on iosSimulatorArm64. The --tests filter takes a
# fully-qualified class name; Gradle runs exactly that class.
run_suite() {
  local label="$1" class="$2"
  local log="/tmp/ve_${class##*.}.log"
  if ./gradlew :shared:iosSimulatorArm64Test --tests "$class" --console=plain >/tmp/"$class.log" 2>&1; then
    pass "$label"
  else
    violation "$label — see /tmp/$class.log" "$(tail -25 /tmp/$class.log | sed 's/^/      /')"
    FAIL=1
  fi
}

echo "═══ video-editor gate ═══"

echo "── A. trim-math suite (Composition + drift-free trim) ──"
run_suite "trim-math (1.1 + 1.2)" "com.breakdex.shared.videoeditor.VideoEditorTest"

echo "── B. viewport suite (cover-scale + clamp + crop rect) ──"
run_suite "viewport (2.1)" "com.breakdex.shared.videoeditor.ViewportTest"

echo "── C. export-machine suite (ExportProgress phases) ──"
run_suite "export-machine (3.1)" "com.breakdex.shared.videoeditor.ExportProgressTest"

echo "── D. seam suite (additive export, button guard, double-tap) ──"
run_suite "seam (3.2)" "com.breakdex.shared.videoeditor.VideoEditorSeamTest"

echo "── E. playback suite (trim-clamped, throttled, tolerance-gated) ──"
run_suite "playback (3.3)" "com.breakdex.shared.videoeditor.PlaybackPositionTest"

# ── F. NOT PROVEN — device-bound until a shell ships the AVFoundation actual ──
echo "── F. device-bound (NOT PROVEN until shell) ──"
NOTPROVEN+=("4.1 iOS AVFoundation actual — real export on device writes a hash-verified asset; rotation/speed/crop render through the platform pipeline (needs device + shell)")
NOTPROVEN+=("4.1 device export — end-to-end export writes bytes whose content hash matches the seam's reported hash (needs device)")

# ── Report ──────────────────────────────────────────────────────────────────
echo ""
if (( FAIL )); then
  echo "video-editor gate: FAIL"
else
  echo "video-editor gate: PASS (bounded by the NOT PROVEN list below)"
fi

if (( ${#NOTPROVEN[@]} > 0 )); then
  echo ""
  echo "── NOT PROVEN ──"
  for line in "${NOTPROVEN[@]}"; do
    echo "  NOT PROVEN: $line"
  done
fi

exit $FAIL
