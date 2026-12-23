#!/usr/bin/env bash
# The instrumentation run, with one retry for two specific mishaps: the
# emulator finishing a module's tests with no results file ("296/296
# completed, 0 failed" and a missing XML), and the emulator dropping an
# install session ("Failed to install-write all apks"). A failing test fails
# twice and is reported the first time, so this cannot turn a real failure green.
#
# A file rather than an inline workflow script: the emulator runner runs an
# inline script one line per shell, so a variable set on one line is gone by the next.
set -u

# The modules' tests run one after another on one emulator, and these three
# take half of that time, so they have an emulator to themselves and all the
# other modules share a second one. `rest` is every module but these, not a
# list of its own: a module added later is tested there without being named
# anywhere. Measured on both API levels, the halves end within half a minute
# of each other.
named=(:navigation :feature:tier:board :feature:play:presentation)
tasks=()
case "${1:-}" in
  named)
    for module in "${named[@]}"; do tasks+=("$module:connectedDebugAndroidTest"); done
    ;;
  rest)
    tasks+=(connectedDebugAndroidTest)
    for module in "${named[@]}"; do tasks+=(-x "$module:connectedDebugAndroidTest"); done
    ;;
  *)
    echo "usage: instrumentation.sh named|rest" >&2
    exit 2
    ;;
esac

adb shell settings put global verifier_verify_adb_installs 0

# The test runner's own lines stream into the job log as the run goes, so a
# hang names the test it stopped on instead of leaving an hour of silence.
adb logcat -c
adb logcat -s TestRunner:I &
logcat_pid=$!

# The whole log too, kept beside the reports: three different API 34 flakes in a
# row left nothing but the runner's lines to say what the system was doing.
reports=build/reports/androidTests
mkdir -p "$reports"
system_log="$reports/emulator-logcat-${1:-}.txt"
adb logcat -v threadtime "*:I" > "$system_log" &
system_logcat_pid=$!

log=instrumentation.log
: > "$log"

# Three runs stopped dead in the middle of compiling, emulator alive, and were
# cancelled at the job's timeout with nothing to say what the build waited for.
# Once Gradle has printed nothing for five minutes, this writes down what every
# JVM is doing, and again a minute later. It only looks: it stops nothing.
dump_jvms() {
  local out="$reports/jvm-silent-${1}-$(date -u +%H%M%S).txt" pid
  {
    free -m
    ps -eo pid,etimes,time,rss,stat,comm --sort=-rss | head -n 15
    for pid in $(pgrep -x java); do
      echo "=== JVM $pid"
      timeout 20 jstat -gcutil "$pid" 1000 3
      timeout 30 jstack -l "$pid"
    done
  } > "$out" 2>&1
  echo "Gradle has been silent for $1 s; thread dumps are in $out"
}
watch_for_silence() {
  local quiet dumped=0
  while sleep 20; do
    quiet=$(($(date +%s) - $(stat -c %Y "$log")))
    if [ "$quiet" -lt 300 ]; then
      dumped=0
    elif [ "$dumped" -eq 0 ] || { [ "$dumped" -eq 1 ] && [ "$quiet" -ge 360 ]; }; then
      dump_jvms "$quiet"
      dumped=$((dumped + 1))
    fi
  done
}
watch_for_silence &
watchdog_pid=$!

# The runner kills the emulator after this script and waits for it to go;
# on API 26 it printed "removeAll" and never went, twenty-two silent minutes
# after a green run until the job's timeout. So it is put down here, hard,
# and the runner's own kill finds nothing left to wait for.
stop_everything() {
  kill "$logcat_pid" "$system_logcat_pid" "$watchdog_pid" 2>/dev/null
  adb emu kill >/dev/null 2>&1
  sleep 5
  pkill -9 -f "avd test" >/dev/null 2>&1
  return 0
}
trap stop_everything EXIT

# Read straight off the pipeline, not after an `if`: a failed `if` with no `else`
# is a success, and `status=$?` there reported every red run green.
./gradlew "${tasks[@]}" 2>&1 | tee "$log"
status=${PIPESTATUS[0]}

if [ "$status" -eq 0 ]; then
  # A green run's log is nobody's evidence, and the reports are uploaded either way.
  rm -f "$system_log"
  exit 0
fi

# What the system did around a failure, in the job log of this very attempt: a
# rerun's upload replaces the reports of the one before.
echo "::group::System events (ANRs, crashes, activity and configuration changes)"
grep -E "ANR in|not responding|FATAL EXCEPTION|Input dispatching timed out|Config changes|onConfigurationChanged|Relaunching|Destroying|START u0|Displayed|WindowManager: Changing focus|lowmemorykiller|Force stopping|Keyguard|TestRunner: (started|failed)" "$system_log" | tail -n 400
echo "::endgroup::"

if grep -q "Could not load test results" "$log"; then
  echo "Retrying: a results file went missing, which is the emulator losing a report rather than a test failing."
elif grep -q "Failed to install-write all apks" "$log"; then
  echo "Retrying: the emulator dropped an install session before any test ran."
else
  exit "$status"
fi

./gradlew "${tasks[@]}"
