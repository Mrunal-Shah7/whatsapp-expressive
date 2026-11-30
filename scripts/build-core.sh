#!/usr/bin/env bash
# Builds the Rust bridge for Android and places libzapfast_ffi.so in android/core/bridge/src/main/jniLibs/<abi>/.
# Runs in WSL2 or Linux CI only, never native Windows (PRD D-24, TRD T-17, §5.6).
#
#   scripts/build-core.sh              # arm64-v8a only
#   scripts/build-core.sh --with-x86   # also x86_64, for the emulator and CI (TRD T-16)
#
# Needs: Rust from rust/rust-toolchain.toml, cargo-ndk, ANDROID_NDK_HOME (a Linux NDK, version NDK_VERSION below).
# UniFFI binding generation joins this script in build-order item 3.
set -euo pipefail

# The pinned NDK (TRD §9.1). CI installs the same version (.github/workflows/ci.yml).
NDK_VERSION="30.0.16248370"

repo="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
with_x86="${WITH_X86:-}"
for arg in "$@"; do
  case "$arg" in
    --with-x86) with_x86=1 ;;
    *) echo "unknown argument: $arg" >&2; exit 2 ;;
  esac
done

: "${ANDROID_NDK_HOME:?ANDROID_NDK_HOME must point to a Linux Android NDK}"
# A missing source.properties reads as no version, so the message below names the problem.
ndk_found="$( (sed -n 's/^Pkg.Revision *= *//p' "$ANDROID_NDK_HOME/source.properties" 2>/dev/null || true) | tr -d '\r')"
if [[ "$ndk_found" != "$NDK_VERSION" ]]; then
  echo "ANDROID_NDK_HOME is NDK '${ndk_found:-unknown}'; this build is pinned to $NDK_VERSION (TRD §9.1)" >&2
  exit 1
fi
# Build on the Linux filesystem for speed (TRD §9.1); CI may override.
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$HOME/.cache/zapfast-target}"

targets=(-t arm64-v8a)
if [[ -n "$with_x86" ]]; then targets+=(-t x86_64); fi

out="$repo/android/core/bridge/src/main/jniLibs"
# Start empty, so an arm64-only build never leaves an older x86_64 library behind for the emulator.
rm -rf "$out"
cd "$repo/rust"
cargo ndk "${targets[@]}" -P 31 -o "$out" build --release -p zapfast-ffi

echo "Built:"
find "$out" -name '*.so' -printf '  %P (%s bytes)\n'
