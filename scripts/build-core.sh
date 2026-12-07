#!/usr/bin/env bash
# Builds the Rust bridge (with the core) for Android into android/core/bridge/src/main/jniLibs/<abi>/, and its
# Kotlin bindings into android/core/bridge/src/main/uniffi/ (TRD §5.6). Both are git-ignored.
# Runs in WSL2 or Linux CI only, never native Windows (PRD D-24, TRD T-17, §5.6).
#
#   scripts/build-core.sh              # arm64-v8a only: the phone (local builds use this)
#   scripts/build-core.sh --with-x86   # also x86_64, for CI's emulator (TRD T-16)
#
# Needs: the core/zapfast submodule; Rust from rust/rust-toolchain.toml; cargo-ndk; cmake; ANDROID_NDK_HOME (a Linux
# NDK, version NDK_VERSION below); for the host build that the bindings come from, the Linux audio headers
# (libasound2-dev, libpipewire-0.3-dev, libclang-dev).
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
if [[ ! -f "$repo/core/zapfast/Cargo.toml" ]]; then
  echo "core/zapfast is empty: run git submodule update --init" >&2
  exit 1
fi
# Build on the Linux filesystem for speed (TRD §9.1); CI may override.
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$HOME/.cache/zapfast-target}"

targets=(-t arm64-v8a)
if [[ -n "$with_x86" ]]; then targets+=(-t x86_64); fi

out="$repo/android/core/bridge/src/main/jniLibs"
bindings="$repo/android/core/bridge/src/main/uniffi"
# Start empty, so an arm64-only build never leaves an older x86_64 library behind for the emulator.
rm -rf "$out"
cd "$repo/rust"
# The core's H.264 codec (openh264) is C++ and needs the NDK's libc++_shared.so beside the library at run time;
# --link-libcxx-shared copies it into each ABI's folder.
cargo ndk "${targets[@]}" -P 31 -o "$out" --link-libcxx-shared build --release --locked -p zapfast-ffi

# The bindings come from an unstripped host build: the release profile strips UniFFI's metadata symbols.
cargo build --locked -p zapfast-ffi
rm -rf "$bindings"
cargo run --locked -q -p uniffi-bindgen -- generate --library "$CARGO_TARGET_DIR/debug/libzapfast_ffi.so" \
  --language kotlin --no-format --out-dir "$bindings"

echo "Built:"
find "$out" -name '*.so' -printf '  %P (%s bytes)\n'
find "$bindings" -name '*.kt' -printf '  uniffi/%P\n'
