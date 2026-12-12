# Build note: CI's emulator waits until Android reports no network (TR-035)

Branch `fix/ci-offline-wait`, from `main` (`6b7fb10`). Built 2026-12-09. Merged as
[PR 23](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/23) (merge `f01231a`, 2026-12-12), CI 6 of 6 green on
`7348fff`, `instrumented` included.

## Problem

CI's `instrumented` job failed at random and passed on a re-run: PR 16, PR 19 (run 1), PR 21 (run 2) and `main`'s
run 61 after PR 21. Each failure was the same four tests: `assertOffline` found an active network, and three `@After`
methods then failed on `lateinit property root has not been initialized` (their `@Before` had thrown first).

## Cause

The job's script (`.github/workflows/ci.yml`, `instrumented`) switched airplane mode on and then waited until a `ping`
to 8.8.8.8 failed. GitHub's runners block ping, so it fails at once whatever the emulator's state: PR 21 run 2's
log says "offline after 1 tries", and then each of the four network tests (`LostKeyTest`, `SmokeTest`, `StopTest`,
`NetworkMonitorTest`) took 15.0 to 15.1 s, `assertOffline`'s full wait, and still saw network 100 active. Whether the
radio was down by then was luck. The `release-build` job, which has not flaked, already waits for
`dumpsys connectivity` to report `Active default network: none`.

## Change

- **CI** (`.github/workflows/ci.yml`, `instrumented`): airplane mode, Wi-Fi off and data off are applied every 2 s
  until `dumpsys connectivity` reports `Active default network: none` three reads in a row, for up to two minutes;
  if Android still reports a network after that, the job stops before any test runs and prints the line. The ping
  checks are gone. The tests' own `assertOffline` stays as the last guard (TRD §10).
- **Docs:** triage (TR-035), the platform review (CI), the index, the handover.

## How it was checked

- **Commands:** `node scripts/check-docs.mjs`: `docs: no findings`. No local run: the change is CI-only, and device
  tests run on the phone only through `scripts/phone-tests.ps1`.
- **CI runs:** see "Timings and runs".

## Timings and runs

| Run | `instrumented` | Whole run |
|---|---|---|
| PR 23, run 1 (`64578a4`) | passed (2 min 43 s) | 19 min 52 s, all six jobs green; `rust` 17 min 07 s (rebuild, `ci.yml` changed) |

Still to do: re-run `instrumented` a few times and read "offline after N tries" in its log.

## Found while building

- Nothing yet.

## Not checked

- `release-build`'s loop has the same useless ping and no final refusal after its loop; it has not flaked, so it is
  left as it is.

## Way back

Revert the merge. The ping-based wait comes back, and with it the random failures.
