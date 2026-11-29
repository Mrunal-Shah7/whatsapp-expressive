# ZapFast for Android

A personal, unofficial WhatsApp client for the owner's own Android phones, linked to their account as a companion
device. **No code exists yet**: the repository holds the product documents and the development cycle. Planned
layout (TRD §3): `core/zapfast/` (Rust core, git submodule of the `Mrunal-Shah7/zapfast` fork), `rust/zapfast-ffi/`
(UniFFI bridge, Rust), `android/` (Kotlin, Jetpack Compose, Material 3 Expressive, Gradle multi-module).

Start with [docs/system-map.md](docs/system-map.md), then [docs/handover.md](docs/handover.md) for where the work
stopped. How work moves and every document's format: [SDLC-GUIDE.md](SDLC-GUIDE.md).

## Commands

None of these exist yet; the scaffold (TR-002) replaces this table with the real commands and their output.
Planned in TRD §9.2, run from the repository root in PowerShell (Rust lines run in WSL2). Each exits non-zero on
failure.

| Check | Command | Healthy output |
|---|---|---|
| Build the core | `.\scripts\wsl-build-core.ps1` (add `-WithX86` for the emulator) | not built yet |
| Build | `.\gradlew :app:assembleDebug` | not built yet |
| Lint | `.\gradlew spotlessCheck detekt lint` | not built yet |
| Unit and screenshot tests | `.\gradlew testDebugUnitTest verifyRoborazziDebug` | not built yet |
| Instrumented tests | `.\gradlew connectedDebugAndroidTest` | not built yet |
| Rust tests (WSL) | `cargo test -p zapfast-ffi` | not built yet |
| Docs check | `node scripts/check-docs.mjs` | `docs: no findings` |

## Conventions

- Planned, from TRD §6.2 (no example file yet; the first change in each area names one): `feature:*` modules
  depend only on `core:designsystem`, `core:model`, `core:data`, never on `core:bridge`; repositories expose
  `core:model` types, never UniFFI types; screens are `XxxRoute` (state) + stateless `XxxScreen` (previewed,
  screenshot-tested); experimental M3E APIs only through `core:designsystem` wrappers (DESIGN §1.3).
- UI looks follow [docs/design/](docs/design/DESIGN.md): behaviour from the PRD, looks from `screens/*.png`, tokens
  from DESIGN.md (DESIGN §1.2). Never port the HTML mocks; never hard-code colours.
- Rust is built only in WSL2 or Linux CI, never native Windows (PRD D-24, TRD T-17).
- IDs: triage `TR-nnn`, later work `LW-nnn`. Write the TRD's own IDs with their document, `TRD T-05`, `TRD TR-3`,
  so they are not mistaken for ours (owner, 2026-11-29).
- Branches `feature/…`, `fix/…`, `hotfix/…`, `chore/…` from `main`; Conventional Commits with the triage ID.
  Nothing reaches `main` without a pull request.
- Do not commit or push unless the owner asks.

## The cycle

1. Every task gets a line in `docs/triage.md` **before any work**, with its path: tiny, light or full.
2. **Tiny** (only looks or wording; no logic, data or permission change; 3 files or fewer): fix it, check it,
   and the pull request body is the record.
3. **Light** (the product should already behave this way): fix it, write `build.md`.
4. **Full** (what the product does changes): `intent.md` → `spec.md` → `plan.md` → code → `build.md`, in
   `docs/changes/NNN-short-name/`. Each is approved before the next starts. No file changes before the plan is
   agreed. Before the spec and the plan are approved, offer an EGM review of each (egm-gate skill).
5. Read the module's system review (`docs/system-review/`) before changing the module; update it in the same pull
   request.
6. When the build departs from the plan, update `plan.md` in the same commit. If it departs from the spec, stop
   and ask the owner.
7. When a branch is cut, add it under "In progress" in `docs/handover.md`. At the end of a session, write the
   handover entry, ending with "Slowed down by".
8. Never guess a product decision. Ask, or write the assumption down as an assumption.
9. Product intent is in the documents listed under "Product documents" in `docs/README.md`; read the section a
   change comes from. Build order: `docs/README.md`, "Build order".

## Done means

- Type check, lint and tests pass, and their output is shown. Fix the code, not the test.
- For a bug: a test that failed before the fix and passes after it.
- The changed journey was walked in the running product, including the way back (delete, cancel, undo, unlink),
  with ordinary and awkward data. See [docs/testing.md](docs/testing.md).
- A screen is done when its Roborazzi images in dark and light match `docs/design/screens/` (DESIGN §13).
- `build.md` is written, with what was **not** checked. The system review is updated.
- A tiny change needs only lint, a before and after screenshot, and a pull request body that says what changed
  and how it was checked.
- `node scripts/check-docs.mjs` is clean.

## Safety

- **The real account.** Hands-on checks run on the owner's main WhatsApp account (owner's choice, 2026-11-29).
  Send, react, edit, delete, forward, call, create groups or change anything only in chats the owner names for
  that run, never to or in front of other people. Never block, report, leave a group, change privacy settings or
  profile, or clear or delete a real chat unless the owner asks for that action in that run.
- **Never run without the owner's go-ahead in that session:** Unlink or Relink, wipe or "start over" of the
  archive, anything that deletes the Keystore key, `scripts/sync-upstream.sh` (pushes the fork), pushing or
  tagging (`v*` tags start a release), anything touching the release keystore or CI secrets.
- **Real even locally:** WhatsApp's servers (every build except `FakeCoreBridge` talks to them), link-preview
  hosts, the GIF provider, GitHub. CI and automated UI tests use `FakeCoreBridge` only; no real WhatsApp traffic
  in CI (TRD §10).
- **Test data:** fixtures in `android/core/testing` (planned) reuse the design mocks' sample names (DESIGN §12).
  Real chats, numbers and message text never go into fixtures, docs, logs, screenshots or commits.
- **Logs** never contain message contents, phone numbers, JIDs, keys or QR/pairing payloads (PRD F-SEC-8).
- Releases need the owner's go-ahead each time. Prepare the release and stop there.
- Secrets and personal data stay out of the repository, the docs and screenshots.

## Rules learned from production

Each comes from an incident in [docs/lessons.md](docs/lessons.md). None yet.

## Rules from bugs already found

Each comes from a fixed bug; the story is in the change named. None yet.

## Things Claude gets wrong

Added when the same mistake happens twice; removed when it stops applying.

- Write any multi-line script to a file (scratchpad) and run the file. Inline heredocs and `node -e` in the Bash
  tool broke on apostrophes and backticks (setup, TR-001).
