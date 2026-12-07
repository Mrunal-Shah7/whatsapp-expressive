#!/usr/bin/env bash
# The start-up check (change 008, spec AC-3, AC-4): installs a signed release APK on a running emulator that has no
# network, opens it, and passes when the core starts and the app draws with no crash. The arm64 APK runs on CI's
# x86_64 emulator through the image's ARM translation. No WhatsApp traffic: it refuses an online device before
# installing anything. The caller switches the network off first.
#
#   scripts/release-startup-check.sh <apk> <log-out>
#
# <log-out> always receives the log of the app's tags (zapfast, AndroidRuntime, DEBUG, libc).
set -euo pipefail

apk="${1:?usage: release-startup-check.sh <apk> <log-out>}"
log="${2:?usage: release-startup-check.sh <apk> <log-out>}"
# Git Bash on Windows would rewrite device paths such as /sdcard/ui.xml into Windows paths.
export MSYS_NO_PATHCONV=1
app=com.xenostar.zapfast
timeout_s=180

save_log() { adb logcat -d -s zapfast:V AndroidRuntime:V DEBUG:V libc:V > "$log" 2>&1 || true; }
fail() {
  echo "Start-up check failed: $1" >&2
  exit 1
}

# Never pipe adb into grep -q here: with pipefail, grep stopping early can fail the pipeline and hide a match.
trap save_log EXIT

# 1. Offline guard: airplane mode on, no default network, and no answer from the internet.
airplane="$(adb shell settings get global airplane_mode_on | tr -d '\r')"
no_network="$(adb shell dumpsys connectivity | tr -d '\r' | grep -c 'Active default network: none' || true)"
if [[ "$airplane" != "1" || "$no_network" -lt 1 ]] || adb shell ping -c 1 -W 2 8.8.8.8 > /dev/null 2>&1; then
  fail "The device is online: refusing to start the app"
fi

# 2. A fresh install once the package manager answers; -g grants the notification permission, so no dialog covers
# the screen.
for _ in $(seq 1 60); do adb shell service check package | grep -q found && break; sleep 2; done
adb uninstall "$app" > /dev/null 2>&1 || true
adb install -g "$apk" > /dev/null
adb logcat -c

# 3 and 4. Open it and wait for the core (translated arm64 code starts slowly). On a freshly booted emulator the
# system can kill a new process that has not attached within 10 s ("failed to attach", before any app code runs), so
# the app is opened again whenever no process is running.
started=""
for ((waited = 0; waited <= timeout_s; waited += 2)); do
  core_log="$(adb logcat -d -s zapfast:I)"
  if grep -q 'core started' <<< "$core_log"; then
    started="$waited"
    break
  fi
  if ! adb shell pidof "$app" > /dev/null 2>&1; then
    echo "Opening $app (${waited} s)"
    adb shell am start -W -n "$app/.MainActivity" > /dev/null
  fi
  sleep 2
done
[[ -n "$started" ]] || fail "The core did not start in $timeout_s s"

# 5. Running, drawn, no crash (the buffer was cleared in step 2 and only the app has started since).
adb shell pidof "$app" > /dev/null || fail "The app is not running"
adb shell uiautomator dump /sdcard/ui.xml > /dev/null
ui="$(adb exec-out cat /sdcard/ui.xml)"
grep -q "package=\"$app\"" <<< "$ui" || fail "The app drew nothing"
crash_log="$(adb logcat -d -b main,crash)"
if grep -E -q 'FATAL EXCEPTION|Fatal signal' <<< "$crash_log"; then fail "The app crashed"; fi

echo "Start-up check passed: core started after $started s"
