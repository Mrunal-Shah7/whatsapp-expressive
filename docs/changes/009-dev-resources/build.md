# Build note: leaner disk and memory use, device tests on the OnePlus (TR-032)

Branch `chore/dev-resources`, from `main` (`2913854`). Built 2026-12-07. Merged as
[PR 14](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/14) (merge `86f6df4`), CI 5 of 5 green.

## Problem

The owner stopped items 6 and 8: the project took too much disk, and builds pushed CPU and memory so high that the
development machine froze several times. The owner also asked to test on the OnePlus instead of an emulator.

## Cause

Measured on 2026-12-07:

- **Disk.** WSL's virtual disk (`D:\WSL\Ubuntu-24.04\ext4.vhdx`) had grown to 132 GB, and a virtual disk never
  shrinks by itself. About 100 GB of that was Rust build output:
  - sessions each set their own `CARGO_TARGET_DIR` (`zapfast-target-item5` 16 GB, `-item6` 2 GB, `zapfast-core-target`
    4 GB);
  - the fork's clone built into its own `target/` (36 GB, then 8 GB);
  - item 2's spike left 32 GB in `~/spike/target*`, plus 3 GB of probe folders.
  On Windows, two merged worktrees held about 2 GB, and the emulator, its AVD and its x86_64 image about 9 GB.
- **Memory and CPU.** The machine has 15.8 GB and 8 cores.
  - No `.wslconfig` existed, so WSL could take 8 GB and all 8 cores, and cargo ran 8 jobs.
  - Gradle had a 4 GB heap, plus its Kotlin daemon.
  - The emulator took 2 to 4 GB.
  - Two sessions (items 6 and 8) built at the same time.

## Change

- **On the machine** (not in the repository):
  - Deleted: the per-session and old Rust build folders, the fork's `target/`, the spike's build output (its source,
    32 MB, kept), two merged worktrees, 14 merged local branches, the emulator, the AVD `zapfast_api35` and the
    `android-35` system image. WSL's used space went from 72 GB to 30 GB (`df`); `fstrim` ran.
  - `%USERPROFILE%\.wslconfig`: WSL capped at 6 GB, 4 cores and 4 GB swap; memory handed back to Windows when idle;
    new virtual disks sparse. Takes effect after `wsl --shutdown` or a reboot.
  - `~/.cargo/config.toml` in WSL: `jobs = 4`.
- **Repository:**
  - `android/gradle.properties`: Gradle heap 3 GB, Kotlin daemon 2 GB, at most 4 workers.
  - `scripts/phone-tests.ps1` (new): runs `core:bridge`'s and the service's instrumented tests on the OnePlus attached
    by USB. It refuses wireless and emulator devices, checks the ABI is arm64-v8a, and remembers the airplane mode,
    Wi-Fi and mobile data settings. It then switches airplane mode on with Wi-Fi and data off and waits until `ping`
    fails. After the tests it reads the result files (no `<failure`, no `tests="0"`, a file per module). In every case
    it puts the network back and stops Gradle.
  - `scripts/wsl-build-core.ps1`, `scripts/build-core.sh`: comments say arm64 is the local build and `-WithX86` is
    for CI.
- **Docs:** `CLAUDE.md` (the core build and instrumented-test rows; a new "Resources and disk" section; a Safety
  rule for device tests); `docs/testing.md`; `docs/system-map.md`; the platform review; triage; the index; the
  handover.

## How it was checked

- **Commands** (2026-12-07):
  - `.\scripts\phone-tests.ps1` with no USB device: stops at once with "No phone attached by USB…"; the script
    parses with no errors.
  - `.\gradlew help` with the new `gradle.properties`: `BUILD SUCCESSFUL`.
  - `node scripts/check-docs.mjs`: `docs: no findings`.
- **Hands-on:** none. The OnePlus was not attached.
- **The way back:** none needed for the repository; on the machine see "Way back".

## Found while building

- Item 2's spike folder in WSL (`~/spike`) and probe folders had been left for a week; the new "Resources and disk"
  rules ask for their removal when the task ends.
- `wsl --manage Ubuntu-24.04 --set-sparse true`, which lets the existing 132 GB disk file give its free space back,
  was refused by the session's permission check. The owner runs it (handover, "Left for the owner").

## Not checked

- `scripts/phone-tests.ps1` on the phone: not attached by USB yet. Its first run is the check: 10 tests, and Wi-Fi,
  data and airplane mode back as they were.
- Whether 6 GB for WSL is enough for the core's link step with 4 jobs; if a build is killed for memory, lower `jobs`
  to 2 before raising the memory.
- `.wslconfig` itself: it applies only after `wsl --shutdown`, which would also stop Docker Desktop, so it was not
  restarted here.

## Way back

Revert the pull request. On the machine: delete `%USERPROFILE%\.wslconfig` and `~/.cargo/config.toml` in WSL. The
emulator can be reinstalled with the SDK manager (`emulator`, `system-images;android-35;google_apis;x86_64`) and the
AVD recreated (Pixel 7, API 35). Deleted build folders rebuild on the next build.
