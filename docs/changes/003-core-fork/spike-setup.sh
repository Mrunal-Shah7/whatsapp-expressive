#!/usr/bin/env bash
# The spike's setup (2026-11-30, change 003), kept as the reference for the plan's commits 1 and 4. Local only:
# a scratch worktree of an upstream clone, never pushed. Run in WSL: spike-setup.sh <upstream clone> <commit>.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
clone="$1"; base="$2"; wt="$HOME/spike/zapfast-core"
OPTIONAL="winit,wl-clipboard-rs,tray-icon,eframe,rfd,arboard,open,fastframe-shell,fastframe-tray,fastframe-titlebar,fastframe-dock,fastframe-desktop,fastframe-instance,fastframe-autostart,fastframe-notifications,fastframe-power,fastframe-update"
GATED="ui app account demo macos autostart single_instance clipboard opener notify updates media_pause backdrop appearance a11y announcer"
git -C "$clone" worktree remove --force "$wt" 2>/dev/null || true
mkdir -p "$HOME/spike"
git -C "$clone" worktree add --detach "$wt" "$base"
cd "$wt"
# Commit 1's Cargo.toml: optional crates, the desktop and core features, the binary's required feature.
python3 "$here/spike-cargo.py" Cargo.toml "$OPTIONAL"
# Commit 4's module gates: the desktop cfg on the line above each module (existing cfgs stay below it).
for m in $GATED; do
  sed -i -E "s/^(pub mod $m;)$/#[cfg(feature = \"desktop\")]\n\1/" src/lib.rs
done
# Everything else.
python3 "$here/spike-patch.py"
cargo fmt --all
