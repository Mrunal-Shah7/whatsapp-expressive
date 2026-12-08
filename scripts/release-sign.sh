#!/usr/bin/env bash
# Signs the unsigned release APK (change 008, TRD §11.2): zipalign, apksigner with signature schemes v2 and v3, then
# checks the result. The key comes from the environment, so it is never an input of the Gradle build.
#
#   KEYSTORE_FILE=… KEYSTORE_PASSWORD=… KEY_ALIAS=… KEY_PASSWORD=… \
#     scripts/release-sign.sh <unsigned.apk> <out.apk> <certs-out.txt>
#
# <certs-out.txt> keeps `apksigner verify --verbose --print-certs` (the certificate's SHA-256 for the notes and the
# comparison with the previous release). BUILD_TOOLS defaults to $ANDROID_HOME/build-tools/36.0.0.
set -euo pipefail

unsigned="${1:?usage: release-sign.sh <unsigned.apk> <out.apk> <certs-out.txt>}"
out="${2:?usage: release-sign.sh <unsigned.apk> <out.apk> <certs-out.txt>}"
certs="${3:?usage: release-sign.sh <unsigned.apk> <out.apk> <certs-out.txt>}"

for name in KEYSTORE_FILE KEYSTORE_PASSWORD KEY_ALIAS KEY_PASSWORD; do
  if [[ -z "${!name:-}" ]]; then
    echo "The release key is not set up: see docs/releasing.md" >&2
    exit 1
  fi
done

tools="${BUILD_TOOLS:-${ANDROID_HOME:-}/build-tools/36.0.0}"
if [[ ! -d "$tools" ]]; then
  echo "build-tools 36.0.0 not found (set BUILD_TOOLS or install build-tools;36.0.0)" >&2
  exit 1
fi
# On Windows (Git Bash) the tools are .bat/.exe files.
zipalign="$tools/zipalign"
apksigner="$tools/apksigner"
if [[ ! -e "$apksigner" && -e "$tools/apksigner.bat" ]]; then apksigner="$tools/apksigner.bat"; fi
if [[ ! -e "$zipalign" && -e "$tools/zipalign.exe" ]]; then zipalign="$tools/zipalign.exe"; fi

aligned="$(mktemp -d)/aligned.apk"
"$zipalign" -P 16 -f 4 "$unsigned" "$aligned"
"$apksigner" sign --ks "$KEYSTORE_FILE" --ks-key-alias "$KEY_ALIAS" \
  --ks-pass env:KEYSTORE_PASSWORD --key-pass env:KEY_PASSWORD \
  --v2-signing-enabled true --v3-signing-enabled true --out "$out" "$aligned"
rm -f "$aligned"
# --min-sdk-version 24 makes apksigner check v2 too: for the app's minSdk 31 it checks only v3 and reports v2
# as false.
"$apksigner" verify --verbose --print-certs --min-sdk-version 24 "$out" | tr -d '\r' > "$certs"

for scheme in "v2 scheme (APK Signature Scheme v2)" "v3 scheme (APK Signature Scheme v3)"; do
  if ! grep -qF "Verified using $scheme: true" "$certs"; then
    echo "Not signed with $scheme" >&2
    exit 1
  fi
done
others="$(unzip -Z1 "$out" | grep '^lib/' | grep -v '^lib/arm64-v8a/' || true)"
if [[ -n "$others" ]]; then
  echo "The release APK holds libraries for other ABIs than arm64-v8a:" >&2
  echo "$others" >&2
  exit 1
fi
echo "Signed: $out (v2, v3; arm64-v8a only)"
