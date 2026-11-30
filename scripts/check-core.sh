#!/usr/bin/env bash
# Checks that the core fork (core/zapfast) builds for Android without its desktop code (change 003, TR-024).
# Runs in WSL2 or Linux CI only, never native Windows (PRD D-24, TRD T-17). Links nothing: the bridge joins the
# core in build-order item 3, and then scripts/build-core.sh builds both.
#
#   scripts/check-core.sh              # arm64-v8a only
#   scripts/check-core.sh --with-x86   # also x86_64
#
# Needs: the submodule checked out, Rust with the Android targets, cargo-ndk, cmake, ANDROID_NDK_HOME (a Linux
# NDK, the version pinned in scripts/build-core.sh).
set -euo pipefail

repo="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
with_x86="${WITH_X86:-}"
for arg in "$@"; do
  case "$arg" in
    --with-x86) with_x86=1 ;;
    *) echo "unknown argument: $arg" >&2; exit 2 ;;
  esac
done

# One pin for both scripts: the NDK version is the one build-core.sh names (TRD §9.1).
NDK_VERSION="$(sed -n 's/^NDK_VERSION="\(.*\)"$/\1/p' "$repo/scripts/build-core.sh")"
: "${NDK_VERSION:?could not read the NDK pin (NDK_VERSION=\"...\") from scripts/build-core.sh}"
: "${ANDROID_NDK_HOME:?ANDROID_NDK_HOME must point to a Linux Android NDK}"
# A missing source.properties reads as no version, so the message below names the problem.
ndk_found="$( (sed -n 's/^Pkg.Revision *= *//p' "$ANDROID_NDK_HOME/source.properties" 2>/dev/null || true) | tr -d '\r')"
if [[ "$ndk_found" != "$NDK_VERSION" ]]; then
  echo "ANDROID_NDK_HOME is NDK '${ndk_found:-unknown}'; this build is pinned to $NDK_VERSION (TRD §9.1)" >&2
  exit 1
fi

core="$repo/core/zapfast"
if [[ ! -f "$core/Cargo.toml" ]]; then
  echo "core/zapfast is empty: run git submodule update --init" >&2
  exit 1
fi

abis=(arm64-v8a)
rust_targets=(aarch64-linux-android)
if [[ -n "$with_x86" ]]; then abis+=(x86_64); rust_targets+=(x86_64-linux-android); fi

cd "$core"
# The core's own rust-toolchain.toml applies here; it names no Android targets.
installed="$(rustup target list --installed)"
for t in "${rust_targets[@]}"; do
  if ! grep -qx "$t" <<<"$installed"; then
    echo "Missing Rust target $t: rustup target add $t" >&2
    exit 1
  fi
done

# Build on the Linux filesystem for speed (TRD §9.1), apart from the bridge's target folder; CI may override.
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$HOME/.cache/zapfast-core-target}"

ndk_targets=()
for abi in "${abis[@]}"; do ndk_targets+=(-t "$abi"); done
cargo ndk "${ndk_targets[@]}" -P 31 build --release --lib --locked --no-default-features --features core

echo "Core-only build OK: $(IFS=,; echo "${abis[*]}" | sed 's/,/, /g')"
