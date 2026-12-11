#!/usr/bin/env bash
# The start-up check (change 008, spec AC-3, AC-4): installs a signed release APK on a running emulator that has no
# network, opens it, and passes when the app draws, the core starts and nothing crashes. Since change 007 a fresh
# install starts no core before Welcome's risk acknowledgment, so the check acknowledges it on the screen. The arm64
# APK runs on CI's x86_64 emulator through the image's ARM translation. No WhatsApp traffic: it refuses an online
# device before installing anything. The caller switches the network off first.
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
  # In CI also as an annotation: the run page shows annotations to anyone, the log only to signed-in users.
  if [[ -n "${GITHUB_ACTIONS:-}" ]]; then echo "::error title=Start-up check failed::$1"; fi
  exit 1
}

# The screen as uiautomator sees it (empty when the dump fails).
ui=""
read_screen() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
  ui="$(adb exec-out cat /sdcard/ui.xml 2>/dev/null || true)"
}

# The texts on the screen, for failure messages.
shown_texts() { grep -o 'text="[^"]\+"' <<< "$ui" | sed 's/^text="//; s/"$//' | head -n 12 | tr '\n' '|' || true; }

# Swipes the screen up by about a third: Welcome is taller than CI's emulator screen, and uiautomator sees only what
# is visible.
scroll_down() {
  local size w h
  size="$(adb shell wm size | tr -d '\r' | grep -o '[0-9]\+x[0-9]\+' | tail -n 1)"
  w="${size%x*}"
  h="${size#*x}"
  adb shell input swipe $((w / 2)) $((h * 2 / 3)) $((w / 2)) $((h / 3)) 300
}

# Taps the middle of the first element whose text is exactly $1, reading the screen for up to 30 s and scrolling down
# when it is not there.
tap_text() {
  local pattern="text=\"$1\"[^>]*bounds=\"\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]\""
  for _ in $(seq 1 15); do
    read_screen
    if [[ "$ui" =~ $pattern ]]; then
      adb shell input tap $(((BASH_REMATCH[1] + BASH_REMATCH[3]) / 2)) $(((BASH_REMATCH[2] + BASH_REMATCH[4]) / 2))
      return 0
    fi
    scroll_down
    sleep 2
  done
  fail "\"$1\" was not on the screen in 30 s (the screen showed: $(shown_texts))"
}

# Never pipe adb into grep -q here: with pipefail, grep stopping early can fail the pipeline and hide a match.
trap save_log EXIT
# Any other failing command (set -e) names itself the same way.
trap 'rc=$?; fail "exit $rc at line $LINENO: $BASH_COMMAND"' ERR

# 1. Offline guard: airplane mode on, no default network, and no answer from the internet.
airplane="$(adb shell settings get global airplane_mode_on | tr -d '\r')"
no_network="$(adb shell dumpsys connectivity | tr -d '\r' | grep -c 'Active default network: none' || true)"
if adb shell ping -c 1 -W 2 8.8.8.8 > /dev/null 2>&1; then ping=answered; else ping=none; fi
if [[ "$airplane" != "1" || "$no_network" -lt 1 || "$ping" != none ]]; then
  fail "The device is online: refusing to start the app (airplane mode $airplane, no-network lines $no_network, ping $ping)"
fi

# 2. A fresh install once the package manager answers; -g grants the notification permission, so no dialog covers
# the screen.
for _ in $(seq 1 60); do
  pm="$(adb shell service check package 2>&1 || true)"
  grep -q found <<< "$pm" && break
  sleep 2
done
adb uninstall "$app" > /dev/null 2>&1 || true
installed="$(adb install -g "$apk" 2>&1)" || fail "adb install: $(tail -n 1 <<< "$installed" | tr -d '\r')"
adb logcat -c

# 3. Open it and wait until it draws (translated arm64 code starts slowly). On a freshly booted emulator the system
# can kill a new process that has not attached within 10 s ("failed to attach", before any app code runs), so the
# app is opened again whenever no process is running.
drawn=""
for ((waited = 0; waited <= timeout_s; waited += 2)); do
  if ! adb shell pidof "$app" > /dev/null 2>&1; then
    echo "Opening $app (${waited} s)"
    adb shell am start -W -n "$app/.MainActivity" > /dev/null
  fi
  read_screen
  if grep -q "package=\"$app\"" <<< "$ui"; then
    drawn="$waited"
    break
  fi
  sleep 2
done
if [[ -z "$drawn" ]]; then
  shown="$(grep -o 'package="[^"]*"' <<< "$ui" | sort -u | tr '\n' ' ' || true)"
  fail "The app drew nothing in $timeout_s s (the screen showed: ${shown:-nothing readable} $(shown_texts))"
fi

# 4. Welcome's risk acknowledgment: "Get started" starts the connection service, which starts the core (change 007).
tap_text "I understand the risk"
sleep 1
tap_text "Get started"

# 5. Wait for the core.
started=""
for ((waited = 0; waited <= timeout_s; waited += 2)); do
  core_log="$(adb logcat -d -s zapfast:I)"
  if grep -q 'core started' <<< "$core_log"; then
    started="$waited"
    break
  fi
  sleep 2
done
[[ -n "$started" ]] || fail "The core did not start in $timeout_s s after the acknowledgment"

# 6. Still running, no crash (the buffer was cleared in step 2 and only the app has started since).
adb shell pidof "$app" > /dev/null || fail "The app stopped after the core started"
crash_log="$(adb logcat -d -b main,crash)"
if grep -E -q 'FATAL EXCEPTION|Fatal signal' <<< "$crash_log"; then fail "The app crashed"; fi

echo "Start-up check passed: drawn after $drawn s, core started $started s after the acknowledgment"
