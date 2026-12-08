# Plan: releases the phones can install and update

**Status:** Merged (PR 16) (agreed by the owner, 2026-12-06; built 2026-12-07; merged 2026-12-08)
**Triage:** [TR-031](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/release-pipeline` from `origin/main` (`2913854`)
**EGM review:** plan 2026-12-06: 2 blocker, 41 major, 24 nit; 21 fixed, 0 contested, 1 escalated, 0 declined (22 consolidated items)

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Shape

Three layers, so CI and a tag share one path:

1. **Gradle** builds an unsigned, R8-shrunk arm64 release APK whose version comes from two Gradle properties.
2. **Scripts** do the rest, the same in CI and on a tag: `scripts/release.mjs` (pure decisions, tested with
   `node:test`), `scripts/make-single-use-key.sh`, `scripts/release-sign.sh` and `scripts/release-startup-check.sh`.
3. **Workflows:** `ci.yml` gains the job `release-build` (single-use key) and runs the script tests; the new
   `release.yml` (tag `v*`) has three jobs, `check` → `build` (Environment `release`, read-only token) → `publish`
   (the only job with `contents: write`, and no key).

Pushes, pull requests and merges for this change are allowed by the owner's task brief (2026-12-06); tags are not.
Repository root below is the checkout root; `android/` holds Gradle.

### Files that change

| File | Change |
|---|---|
| `android/app/build.gradle.kts` | edited (code below): version from properties, `CORE_COMMIT`, release build type, ABI filters |
| `android/app/proguard-rules.pro` | new: a header comment only; app-level rules stay empty (Hilt, Compose and DataStore ship their own) |
| `android/core/bridge/build.gradle.kts` | edited: `defaultConfig { consumerProguardFiles("consumer-rules.pro") }` |
| `android/core/bridge/consumer-rules.pro` | new: `-keep class com.sun.jna.** { *; }`, `-keep class * implements com.sun.jna.** { *; }`, `-keepclassmembers class * extends com.sun.jna.** { public *; }`, `-keep class uniffi.zapfast_ffi.** { *; }`, `-dontwarn java.awt.**`. Policy: any further class R8 reports missing gets its own `-dontwarn` line here with a comment, recorded under "Decided while building" |
| `android/app/src/test/kotlin/com/xenostar/zapfast/BuildConfigTest.kt` | new: `coreCommitIsAFullSha` (matches `^[0-9a-f]{40}$`; `unknown` fails it on purpose: tests run in a git checkout), `debugVersionIsDev` (`VERSION_NAME == "0.0.0-dev"`, `VERSION_CODE == 1`). Unit tests: 117 in 32 classes |
| `android/app/src/main/res/mipmap-anydpi/ic_launcher.xml` | new: `<adaptive-icon>` with `<background android:drawable="@color/ic_launcher_background"/>`, `<foreground android:drawable="@drawable/ic_launcher_foreground"/>`, `<monochrome android:drawable="@drawable/ic_launcher_monochrome"/>` |
| `android/app/src/main/res/drawable/ic_launcher_foreground.xml` | new, 108 x 108 dp, viewport 108 x 108: path 1, the cookie (path data from the tool below), fill `#00A884`; then `<group translateX="36" translateY="36" scaleX="0.0375" scaleY="0.0375">` holding the filled `bolt` path copied from `android/core/designsystem/src/main/res/drawable/zap_ic_bolt_filled.xml` (viewport 960, so 36 dp, centred), fill `#FFFFFF` |
| `android/app/src/main/res/drawable/ic_launcher_monochrome.xml` | new: the same bolt group alone, fill `#FFFFFF` (themed icons tint it) |
| `android/app/src/main/res/values/ic_launcher_background.xml` | new: `<color name="ic_launcher_background">#E6F6F1</color>` |
| `android/app/tools/make-launcher-icon.mjs` | new, Node, no dependencies: prints the cookie's path data, a nine-lobed scalloped circle `r(θ) = 27 · (1 + 0.08 · cos(9θ))` around (54, 54), first lobe pointing up, sampled at 360 points as `M…L…Z` with two decimals (outer diameter 58.3 dp, inside the 66 dp safe zone). Not run by the build; its output is pasted into the foreground file. No Kotlin names `MaterialShapes` (`expressiveOptInCheck`) |
| `android/app/src/main/AndroidManifest.xml` | edited: `android:icon="@mipmap/ic_launcher"` on `<application>`; no `android:roundIcon` attribute |
| `scripts/release.mjs` | new (below) |
| `scripts/release.test.mjs` | new (below, "Test cases") |
| `scripts/make-single-use-key.sh` | new (below) |
| `scripts/release-sign.sh` | new (below) |
| `scripts/release-startup-check.sh` | new (below) |
| `.github/workflows/ci.yml` | edited: header comment drops "the size check"; `docs` job adds `node --test "scripts/*.test.mjs"`; `changes` job adds output `release` (below); new job `release-build` (below) |
| `.github/workflows/release.yml` | new (below) |
| `docs/releasing.md` | new (below) |
| `docs/changes/008-release-pipeline/{intent,spec,plan,build}.md` | the change's records; `build.md` from the build-note skill |
| `docs/system-review/10-platform.md` | edited: How it works (release build, versions, workflows, icon), Rules it enforces (tag rules, certificate rule, Environment, start-up check, key never a build input), Problems #2 (release size measured; debug carries two ABIs), Planned changes row, Not yet checked |
| `docs/system-map.md` | edited: "How it deploys" describes the built pipeline |
| `CLAUDE.md` | edited, Commands: lint row without `MissingApplicationIcon`; unit tests 117 in 32 classes; new rows `node --test "scripts/*.test.mjs"` (healthy: `# fail 0`) and `.\gradlew :app:assembleRelease` (unsigned arm64 APK in `app/build/outputs/apk/release/`) |
| `docs/README.md`, `docs/triage.md`, `docs/handover.md` | build-order row 8, Changes line, `LW-004` points to `docs/releasing.md`; TR-031 state; "In progress" line |
| `PRD.md`, `TRD.md` | edited only after the owner approves the wording in the appendix, in the pull request |

Not committed: the local signed APKs, keys and logcat (scratchpad, outside the repository), the AC-13 screenshots
(sent to the owner, kept out of the repository), `actionlint` (downloaded into WSL's `~/bin`).

Migrations: none.

### `android/app/build.gradle.kts`

```kotlin
val repoRoot = rootProject.projectDir.parentFile
val coreCommit = providers.exec {
    workingDir = repoRoot
    commandLine("git", "rev-parse", "HEAD:core/zapfast")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim() }.map { if (Regex("^[0-9a-f]{40}$").matches(it)) it else "unknown" }

android {
    defaultConfig {
        versionCode = providers.gradleProperty("zapfast.versionCode").orNull?.toInt() ?: 1
        versionName = providers.gradleProperty("zapfast.versionName").orNull ?: "0.0.0-dev"
        buildConfigField("String", "CORE_COMMIT", "\"${coreCommit.get()}\"")
    }
    buildTypes {
        debug { ndk { abiFilters += listOf("arm64-v8a", "x86_64") } }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            ndk { abiFilters += "arm64-v8a" }
        }
    }
}
```

No signing config: AGP writes `android/app/build/outputs/apk/release/app-release-unsigned.apk` and
`android/app/build/outputs/mapping/release/mapping.txt`. R8 full mode is AGP's default.

### `scripts/release.mjs`

Node 24, ES module, no dependencies. Exports, each pure; refusals throw `Error(message)`:

| Export | Does |
|---|---|
| `parseTag(tag) → {name, code}` | `^v(0\|[1-9]\d*)\.(0\|[1-9]\d?)\.(0\|[1-9]\d?)$`; code `A*10000+B*100+C`; refuses code 0 (`v0.0.0`) and code above 2,100,000,000. Message: `Not a release tag: <tag> (vMAJOR.MINOR.PATCH, no leading zeros, MINOR and PATCH 0-99)` |
| `published(releases) → [{tag, code}]` | from `gh release list --json tagName,isDraft` JSON: drops drafts and tags that are not release tags; sorted by code |
| `checkTag({tag, onMain, ciRun, releases, keySet}) → {version, code, previous, prerelease}` | refuses in this order: not a release tag; `<tag> is not on main`; `CI has not passed on main for this commit` (when `ciRun` is not a positive integer: `""`, `"null"`, `"0"`); `<tag> is already released`; `<version> is not higher than <highest published version>`; `The release key is not set up: see docs/releasing.md`. `previous` is the highest published tag or `""`; `prerelease` is MAJOR = 0 |
| `recheck({tag, releases})` | only "already released" and "not higher" |
| `sizeLine(bytes)` | `Release APK: <(bytes/1e6).toFixed(1)> MB (NFR-8 limit 45 MB)`, plus ` - over the NFR-8 limit` when `bytes > 45_000_000` |
| `certDigest(text)` | the hex after `Signer #1 certificate SHA-256 digest: ` in `apksigner verify --print-certs` output (lowercase, no colons); throws `No signer certificate found` |
| `sameCert(newText, previousText, previousTag)` | refuses with `The signing certificate differs from <previousTag>'s`; returns the digest |
| `buildNotes({version, prerelease, previous, changes, sizeBytes, sha256, coreCommit, fingerprint}) → {title, prerelease, assets, body}` | title `ZapFast <version>`; assets `zapfast-<v>-arm64-v8a.apk`, `SHA256SUMS`, `zapfast-<v>-mapping.txt`; body: `First release` when `previous` is `""`, else `changes`; then lines `Core: <commit>`, `Size: <x.y> MB`, `SHA-256: <hash>`, `Signing certificate SHA-256: <fingerprint>` |

CLI, run only when the file is the entry point (`import.meta.main`); JSON on stdout, the refusal message on stderr
with exit 1:

- `check --tag T --on-main true|false --ci-run R --releases FILE --key-set true|false`
- `recheck --tag T --releases FILE`
- `size --bytes N`
- `same-cert --new FILE --previous FILE --previous-tag T`
- `fingerprint --certs FILE` (prints the digest)
- `notes --version V --prerelease true|false --previous T --changes FILE --size-bytes N --sha256 H --core-commit C --fingerprint F`

### Test cases (`scripts/release.test.mjs`)

1. `parseTag`: `v0.1.0` → 0.1.0/100; `v1.1.0` → 1.1.0/10100; `v0.99.99` → 9999; `v1.0.0` → 10000; refused: `v0.1`,
   `v0.1.0-rc1`, `0.1.0`, `v0.01.0`, `v0.100.0`, `v0.0.0`, `v21000.0.0`.
2. `checkTag` refuses each condition alone with its message; with several failing at once, the first in order.
3. `ciRun` values `""`, `"null"`, `"0"`, `"abc"` refused; `"123"` passes.
4. A draft with this tag is not "already released"; a published one is. Drafts and non-release tags (`nightly`) are
   ignored for "highest". Equal version refused; lower refused; higher passes; `previous` is the highest published.
5. `recheck` refuses a tag published meanwhile and a higher version published meanwhile.
6. `sizeLine(45_000_000)` has no suffix; `45_000_001` has it; `41_234_567` → `41.2 MB`.
7. `sameCert`: equal digests pass; different refused with the tag; output without a `Signer #1` line refused.
8. `buildNotes`: `0.1.0` pre-release with `previous` `""` → body starts `First release`; `1.1.0` not pre-release, body
   starts with `changes`; asset names exact.

### `scripts/make-single-use-key.sh <dir>`

`set -euo pipefail`; `mkdir -p <dir>`; password `$(openssl rand -hex 24)`; `keytool -genkeypair -keystore
<dir>/key.p12 -storetype PKCS12 -alias zapfast-ci -keyalg RSA -keysize 2048 -validity 1 -dname "CN=ZapFast CI
single-use" -storepass:env PW -keypass:env PW` (PKCS12 uses one password for both); when `$GITHUB_ACTIONS` is set,
prints `::add-mask::<password>` first; writes `<dir>/key.env` with `KEYSTORE_FILE=<dir>/key.p12`,
`KEYSTORE_PASSWORD=…`, `KEY_ALIAS=zapfast-ci`, `KEY_PASSWORD=…`. Callers `source` it inside one step, so two keys never
share variables.

### `scripts/release-sign.sh <unsigned.apk> <out.apk> <certs-out.txt>`

`set -euo pipefail`; needs `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`; each empty one stops it
with `The release key is not set up: see docs/releasing.md`. Tools from `BUILD_TOOLS="${BUILD_TOOLS:-$ANDROID_HOME/build-tools/36.0.0}"`
(refuses `build-tools 36.0.0 not found` if missing; on Windows the caller sets `BUILD_TOOLS` and the `.bat` names are
used when `apksigner` is absent). Then: `zipalign -P 16 -f 4 <unsigned> <tmp-aligned>`; `apksigner sign --ks
"$KEYSTORE_FILE" --ks-key-alias "$KEY_ALIAS" --ks-pass env:KEYSTORE_PASSWORD --key-pass env:KEY_PASSWORD
--v2-signing-enabled true --v3-signing-enabled true --out <out.apk> <tmp-aligned>`; `apksigner verify --verbose
--print-certs <out.apk> > <certs-out.txt>`; fails unless the file has `Verified using v2 scheme (APK Signature Scheme
v2): true` and `Verified using v3 scheme (APK Signature Scheme v3): true`; fails if `unzip -Z1 <out.apk> | grep '^lib/'
| grep -v '^lib/arm64-v8a/'` prints anything.

### `scripts/release-startup-check.sh <apk> <log-out>`

`set -euo pipefail`; `trap` on EXIT writes `adb logcat -d -s zapfast:V AndroidRuntime:V DEBUG:V libc:V > <log-out>`
(tags only; an unlinked app offline has no message content, and the tags carry none).

1. Offline guard, before anything is installed: refuse with `The device is online: refusing to start the app` unless
   `adb shell settings get global airplane_mode_on` is `1`, `adb shell dumpsys connectivity | grep -c 'Active
   default network: none'` is at least 1, and `adb shell ping -c 1 -W 2 8.8.8.8` fails.
2. `adb uninstall com.xenostar.zapfast || true`; `adb install -g <apk>` (`-g` grants the notification permission, so
   no dialog covers the screen); `adb logcat -c`.
3. `adb shell am start -W -n com.xenostar.zapfast/.MainActivity`.
4. Every 2 s for up to 180 s (translated arm64 code starts slowly): pass on to 5 when `adb logcat -d -s zapfast:I`
   contains `core started`; fail on timeout with `The core did not start in 180 s`.
5. `adb shell pidof com.xenostar.zapfast` must answer (`The app is not running`); `adb shell uiautomator dump
   /sdcard/ui.xml` then `adb exec-out cat /sdcard/ui.xml | grep -q 'package="com.xenostar.zapfast"'` (`The app drew
   nothing`); `adb logcat -d -b main,crash` must contain neither `FATAL EXCEPTION` nor `Fatal signal` (the buffer was
   cleared in step 2 and the app is the only thing started since) (`The app crashed`).
6. Prints `Start-up check passed: core started after <n> s`.

The caller turns the network off first, with the loop the `instrumented` job already uses (airplane mode on, Wi-Fi and
data off, repeated until a ping fails, for up to a minute).

### `ci.yml`

- `changes` job, new output `release`: `true` on any push to `main`, or on a pull request whose diff touches
  `^(android/|rust/|core/|scripts/|\.github/workflows/|\.gitmodules)`.
- New job `release-build`: `needs: [rust, changes]`, `if: needs.changes.outputs.release == 'true'`, `ubuntu-latest`,
  `timeout-minutes: 45`, `env: OUT: ${{ github.workspace }}/out`. Steps (working directory the repository root unless
  marked):
  1. `actions/checkout@v4`; `actions/download-artifact@v4` `name: core-artifacts`, `path: android/core/bridge/src/main`;
     `actions/setup-java@v4` temurin 21; `gradle/actions/setup-gradle@v4`; `actions/setup-node@v4` node 24;
     `"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --install "build-tools;36.0.0"`.
  2. (`android/`) `./gradlew :app:assembleRelease`.
  3. `scripts/make-single-use-key.sh "$RUNNER_TEMP/key1"`; `set -a; . "$RUNNER_TEMP/key1/key.env"; set +a`;
     `mkdir -p "$OUT"`; `scripts/release-sign.sh android/app/build/outputs/apk/release/app-release-unsigned.apk
     "$OUT/zapfast-0.0.0-dev-arm64-v8a.apk" "$RUNNER_TEMP/certs.txt"`; `(cd "$OUT" && sha256sum
     zapfast-0.0.0-dev-arm64-v8a.apk > SHA256SUMS)`; `cp android/app/build/outputs/mapping/release/mapping.txt
     "$OUT/zapfast-0.0.0-dev-mapping.txt"` (one step, so key 1's variables live only there).
  4. Summary and would-be notes: `node scripts/release.mjs size --bytes $(stat -c %s "$OUT"/*.apk) >>
     "$GITHUB_STEP_SUMMARY"`; for `0.1.0` (prerelease true) and `1.1.0` (false): `node scripts/release.mjs notes …
     --previous "" --changes /dev/null --core-commit $(git rev-parse HEAD:core/zapfast) --fingerprint $(node
     scripts/release.mjs fingerprint --certs "$RUNNER_TEMP/certs.txt") --sha256 $(cut -d' ' -f1 "$OUT/SHA256SUMS")
     > "$OUT/notes-<v>.json"`.
  5. Two-key check (AC-10), one step: `make-single-use-key.sh "$RUNNER_TEMP/key2"`, source it in a subshell, sign the
     same unsigned APK to `$RUNNER_TEMP/other.apk` with certs `$RUNNER_TEMP/other-certs.txt`; `if node
     scripts/release.mjs same-cert --new "$RUNNER_TEMP/other-certs.txt" --previous "$RUNNER_TEMP/certs.txt"
     --previous-tag v0.0.0-ci; then echo "same-cert accepted a different key"; exit 1; fi`.
  6. Enable KVM (as `instrumented`); `reactivecircus/android-emulator-runner@v2` with `instrumented`'s `api-level`,
     `arch`, `target`, `emulator-options`, `working-directory: android`, and a script of the offline loop then
     `../scripts/release-startup-check.sh "$OUT/zapfast-0.0.0-dev-arm64-v8a.apk" "$OUT/startup-logcat.txt"`.
  7. `if: always()`: `actions/upload-artifact@v4` `name: release-build`, `path: out/`, `retention-days: 14`.

### `release.yml`

```yaml
name: release
on:
  push:
    tags: ['v*']
permissions:
  contents: read
concurrency:
  group: release
  cancel-in-progress: false
```

Every job: `env: GH_TOKEN: ${{ github.token }}, GH_REPO: ${{ github.repository }}, TAG: ${{ github.ref_name }}`;
`actions/setup-node@v4` node 24.

- **`check`** (`permissions: contents: read, actions: read`): checkout `fetch-depth: 0`; facts in one step:
  `if git merge-base --is-ancestor "$GITHUB_SHA" origin/main; then on_main=true; else on_main=false; fi`;
  `ci_run=$(gh api "repos/$GH_REPO/actions/workflows/ci.yml/runs?head_sha=$GITHUB_SHA&branch=main&event=push&status=success"
  --jq '.workflow_runs[0].id // empty')`; `gh release list --json tagName,isDraft --limit 1000 > releases.json`;
  `node scripts/release.mjs check --tag "$TAG" --on-main $on_main --ci-run "$ci_run" --releases releases.json
  --key-set "${{ vars.RELEASE_KEY_READY == 'true' }}" > check.json`. Outputs `version`, `code`, `previous`,
  `prerelease` (from `check.json` with `jq -r`) and `ci_run`.
- **`build`** (`needs: check`, `environment: release`, `permissions: contents: read, actions: read`,
  `timeout-minutes: 45`): checkout; `actions/download-artifact@v4` `name: core-artifacts`, `path:
  android/core/bridge/src/main`, `run-id: ${{ needs.check.outputs.ci_run }}`, `github-token: ${{ github.token }}`;
  Java, Gradle, build-tools as in CI; (`android/`) `./gradlew :app:assembleRelease
  -Pzapfast.versionName=<version> -Pzapfast.versionCode=<code>`; sign in one step with `env: KEYSTORE_B64:
  ${{ secrets.ZAPFAST_KEYSTORE_B64 }}, KEYSTORE_PASSWORD: ${{ secrets.ZAPFAST_KEYSTORE_PASSWORD }}, KEY_ALIAS: ${{
  secrets.ZAPFAST_KEY_ALIAS }}, KEY_PASSWORD: ${{ secrets.ZAPFAST_KEY_PASSWORD }}`: first `[ -n "$KEYSTORE_B64" ]`
  (else the missing-key message, exit 1), then `printf '%s' "$KEYSTORE_B64" | base64 -d >
  "$RUNNER_TEMP/release.p12"`, `KEYSTORE_FILE="$RUNNER_TEMP/release.p12"`, `release-sign.sh` into
  `out/zapfast-<v>-arm64-v8a.apk` with `out/certs.txt`; sums and map as in CI; when `previous` is not empty: `gh
  release download "$previous" -p '*-arm64-v8a.apk' -D "$RUNNER_TEMP/prev"`, `apksigner verify --print-certs` on it
  into `$RUNNER_TEMP/prev-certs.txt`, `release.mjs same-cert`; `facts.json` with size, sha256, `git rev-parse
  HEAD:core/zapfast` and the fingerprint; start-up check as in CI; upload `out/` as artifact `release` (`if:
  always()`).
- **`publish`** (`needs: [check, build]`, `permissions: contents: write`): checkout; download artifact `release` to
  `out/`; changes: when `previous` is not empty, `gh api -X POST "repos/$GH_REPO/releases/generate-notes" -f
  tag_name="$TAG" -f previous_tag_name="$previous" --jq .body > changes.md`, else empty; `release.mjs notes` from
  `facts.json` into `notes.json`; if `gh release view "$TAG" --json isDraft --jq .isDraft 2>/dev/null` prints `true`,
  `gh release delete "$TAG" --yes` (the tag stays); `gh release create "$TAG" --draft --verify-tag --title "$(jq -r
  .title notes.json)" --notes-file <(jq -r .body notes.json) $( [ "$(jq -r .prerelease notes.json)" = true ] && echo
  --prerelease ) out/zapfast-*-arm64-v8a.apk out/SHA256SUMS out/zapfast-*-mapping.txt`; `gh release download "$TAG" -D
  "$RUNNER_TEMP/check"` and `(cd "$RUNNER_TEMP/check" && sha256sum -c SHA256SUMS)`; fresh `gh release list` and
  `release.mjs recheck`; `gh release edit "$TAG" --draft=false`.

### `docs/releasing.md`

1. **Make the release key once** (TRD §11.3), in WSL: `keytool -genkeypair -keystore zapfast-release.p12 -storetype
   PKCS12 -alias zapfast -keyalg RSA -keysize 4096 -validity 10950 -dname "CN=ZapFast"`; one password for store and
   key; copy the file and password to the password manager and to an encrypted USB drive; never into the repository.
   Its fingerprint: `keytool -list -v -keystore zapfast-release.p12 -alias zapfast` (SHA256 line).
2. **The `release` Environment:** Settings → Environments → New `release`; Deployment branches and tags: Selected,
   add tag rule `v*`; Required reviewers: the owner. Secrets in the Environment: `ZAPFAST_KEYSTORE_B64` (`base64 -w 0
   zapfast-release.p12`), `ZAPFAST_KEYSTORE_PASSWORD`, `ZAPFAST_KEY_ALIAS` (`zapfast`), `ZAPFAST_KEY_PASSWORD` (the
   same password). Then the repository variable `RELEASE_KEY_READY` = `true` (Settings → Secrets and variables →
   Actions → Variables).
3. **Cut a release:** on an up-to-date `main` whose CI passed, `git tag v0.1.0` and `git push origin v0.1.0`, one tag
   at a time (a third tag pushed while one runs and one waits cancels the waiting one; re-run it). Approve the run when
   GitHub asks. If CI's `core-artifacts` of that commit have expired (90 days by default), re-run CI on `main` first.
4. **The first release:** compare the notes' "Signing certificate SHA-256" with step 1's fingerprint (lowercase, no
   colons in the notes).
5. **Obtainium, once per phone:** Add app → `https://github.com/Mrunal-Shah7/whatsapp-expressive`; "Include
   pre-releases" on; "Filter APKs by regular expression" `arm64-v8a\.apk$`. Releases go on the Moto; debug builds stay
   on the OnePlus and the emulator until v1 (spec question 4).
6. **Check a download:** `sha256sum -c SHA256SUMS` in the folder holding both files.
7. **A wrong release:** fix forward with a higher version; Android refuses a lower one without an uninstall, which
   loses the link and the archive.

### Order of work

1. **Docs and branch:** cut `feature/release-pipeline` from `origin/main`; the change's documents, triage, README,
   handover "In progress", platform review Planned changes. Check: `node scripts/check-docs.mjs`.
2. **`release.mjs` and its tests;** `ci.yml`'s `docs` step. Check: `node --test "scripts/*.test.mjs"`.
3. **Gradle and R8:** `build.gradle.kts`, rules, `BuildConfigTest`. Locally with the core copied from the
   `connection-service-625c0a` worktree (`git diff --stat 5295232 origin/main -- rust core scripts/build-core.sh` was
   empty on 2026-12-06): `.\gradlew :app:assembleRelease :app:assembleDebug`, `spotlessCheck detekt lint`, `test`,
   `verifyRoborazziDebug`. Record both APK sizes.
4. **The start-up check locally,** in Git Bash on Windows with `$ANDROID_HOME/platform-tools` on PATH,
   `ANDROID_SERIAL=emulator-5554`, emulator `zapfast_api35` in airplane mode: key from `make-single-use-key.sh` (JDK
   keytool), `release-sign.sh` with `BUILD_TOOLS=D:/AppData/AndroidStudio/Sdk/build-tools/36.0.0`, outputs in the
   scratchpad; run the check (AC-3); once with the network on (AC-4); the R8 probe: remove the `uniffi` keep rule,
   rebuild, the check must fail, put it back (AC-5).
5. **The launcher icon:** tool, drawables, manifest; screenshots on the emulator in light, dark and themed icons sent to
   the owner for approval (spec question 2); lint without `MissingApplicationIcon`.
6. **`make-single-use-key.sh`, `ci.yml` `release-build`, `release.yml`, `docs/releasing.md`:** `actionlint` v1.7.7
   in WSL on both workflows; push; open the pull request; its CI is the rehearsal (AC-1, AC-2, AC-3, AC-6, AC-9,
   AC-10, AC-11).
7. **Docs:** system review, system map, `CLAUDE.md`; the appendix's wording in the pull request body for the owner,
   applied after approval; `build.md` (build-note skill).

### Risks

- **R8 strips something used by reflection** (JNA, UniFFI callbacks, Hilt, DataStore): the start-up check catches
  start-up paths only (spec, Risks). Riskiest step: 3–4.
- **The release APK does not run under translation:** seen in step 4 first. No fallback keeps the spec: stop and ask
  the owner.
- **The cross-run artifact has expired** (GitHub's default 90 days unless the repository sets less): `build` fails at
  the download; `releasing.md` step 3 says to re-run CI on `main`.
- **`RELEASE_KEY_READY` true while a secret is missing:** the `build` job checks the keystore secret and
  `release-sign.sh` the other three, before signing; nothing is published.
- **Untested until the first tag:** the three `release.yml` jobs as a whole (permissions, Environment, publish);
  their decisions are tested in `release.test.mjs` and the shared scripts run in every CI release build. Recorded in
  build.md, "Not checked".
- **Pushing (EGM, escalated):** `CLAUDE.md` says not to push unless the owner asks; this plan relies on the owner's task brief (2026-12-06), which allows pushes, pull requests and merges for this work and no tags. The owner confirms by agreeing to this plan.
- **CI time:** estimated 10 to 15 minutes more on pull requests that touch the build; the measured figure goes in
  build.md.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | This PR's `release-build`: passed; its artifact list; the Releases page empty |
| AC-2 | `release-sign.sh`'s checks in that job; by hand on the downloaded artifact: `unzip -Z1`, `apksigner verify --verbose`, `sha256sum -c` |
| AC-3 | That job's start-up output and `startup-logcat.txt`; step 4 locally |
| AC-4 | Step 4 with the network on: refused before installing |
| AC-5 | Step 4's probe, recorded in build.md |
| AC-6 | That run's summary |
| AC-7 | Test cases 1; `BuildConfigTest`; `aapt2 dump badging` on a local build with `-Pzapfast.versionName=0.1.0 -Pzapfast.versionCode=100` |
| AC-8 | Test cases 1–5, in CI's `docs` job |
| AC-9 | Test cases 8; the PR's `notes-0.1.0.json`, `notes-1.1.0.json` |
| AC-10 | Test cases 7; the PR job's two-key step |
| AC-11 | The downloaded job log searched for `-----BEGIN`, `MII` (a base64 key's start) and the masked `***` being the only form of the password; recorded in build.md |
| AC-12 | `docs/releasing.md` in the PR |
| AC-13 | Emulator screenshots; lint output |
| AC-14 | All `CLAUDE.md` commands, output in build.md |

Commands: `node --test "scripts/*.test.mjs"`, `node scripts/check-docs.mjs`, `.\gradlew spotlessCheck detekt lint`,
`.\gradlew test`, `.\gradlew verifyRoborazziDebug`, `.\gradlew :app:assembleDebug :app:assembleRelease`, `.\gradlew
--continue :core:bridge:connectedDebugAndroidTest :service:connectedDebugAndroidTest` (the bridge's build changes).
Rust is unchanged. Hands-on: the emulator only. The first real release is the owner's; the way back is a higher
release.

### Rejected alternatives

- **Reusable workflows shared by `ci.yml` and `release.yml`:** the signing job must sit behind the `release`
  Environment only on a tag; an Environment chosen by an input would either put CI behind the owner's approval or need
  an empty Environment name, which GitHub does not document. Shared scripts give one path.
- **AGP's `signingConfig` reading the secrets:** puts the key into Gradle's inputs; signing after the build keeps it
  out (spec rule), as TRD §11.2 says.
- **Building the core again in `release.yml`:** 17 to 80 minutes, and a different binary from the one CI tested.
- **The version and tag rules in Gradle or a JVM test:** build-logic has no tests, and `./gradlew test` does not run
  an included build's; Node already runs in CI.
- **Matching the link screen's text:** item 6 replaces that screen; any node of the app's package survives it.
- **Generating the cookie with `androidx.graphics.shapes`:** only `core:designsystem` may name `MaterialShapes`, and
  a scalloped circle is what the owner approves from a screenshot either way.

### Appendix: wording proposed for the owner (spec question 5)

- **PRD D-06:** "… Repository `Mrunal-Shah7/whatsapp-expressive`, **public** (owner, 2026-12-06) …".
- **PRD §13:** "Pre-releases are tagged `v0.<minor>.<patch>` and published as GitHub pre-releases; Obtainium tracks
  them. The first full release, after the last build-order item, is `v1.1.0` (owner, 2026-12-06)." M8 exit:
  "`v1.1.0` tag; Obtainium installs and updates".
- **PRD §14 item 5:** unchanged text; "v1.0" in §14's heading reads "v1 (`1.1.0`)".
- **TRD §11.1 item 5:** "**release build** (item 8): build the signed arm64 release APK with a single-use key, report
  its size against NFR-8's 45 MB in the run summary (report only, owner 2026-12-06), and run the start-up check."
- **TRD §11.2:** asset `zapfast-<version>-mapping.txt`; "the repository is public: Obtainium needs no token"; the
  secrets live in the `release` Environment (tags `v*`, owner's approval); the core comes from the passing CI run.
- Changelog lines in both, dated when applied.

## Decided while building

- **`apksigner verify --min-sdk-version 24`** in `release-sign.sh`: for the app's minSdk 31 apksigner checks only v3
  and reports v2 as `false`, although both are signed; with 24 it checks both (seen 2026-12-06).
- **The start-up check opens the app again while no process runs**, and waits for the package manager: on a freshly
  booted emulator the first launch was killed with "failed to attach" (a 10 s system limit, before any app code ran).
  `MSYS_NO_PATHCONV=1` so the script also runs in Git Bash. The CI offline loop also waits for "Active default network:
  none", as the script's guard does (the guard refused once while the network was still dropping).
- **No local emulator** (TR-032, change 009, merged while this was paused; `CLAUDE.md`, "Resources and disk"):
  - AC-3 and AC-4 were run locally on 2026-12-06, before the emulator was deleted; CI's `release-build` runs AC-3 on
    every pull request.
  - AC-5 (the R8 probe) moves to CI: a temporary commit on this pull request removes the bridge's keep rules, its
    `release-build` must fail, and the next commit reverts it.
  - AC-13: `LauncherIconScreenshotTest` (Roborazzi, dark and light) shows the icon through a round and a rounded-square
    mask and the themed icon, for the owner's approval; the owner sees it on a phone at the first install.
- **The cookie is drawn with 18 cubic Béziers**, not 360 points: lint's `VectorPath` warned at 4,321 characters; now
  521. `android/app/lint.xml` ignores `ChromeOsAbiSupport` (release is arm64 only, PRD D-15).
- **No `actionlint`:** downloading an executable is outside what this session may do without asking; both workflows
  are parsed as YAML (`python3 yaml.safe_load` in WSL), `ci.yml` runs in this pull request, and `release.yml`'s
  decisions are covered by `release.test.mjs`.
- **Unit tests 118 in 33 classes** (the plan said 117 in 32): `LauncherIconScreenshotTest` is a test class too.
  Screenshot images 86 (`app` 4, `core:designsystem` 82).
- Lint also reports `GradleDependency` and `NewerVersionAvailable` for the version catalog: new upstream releases
  since 2026-12-02, unrelated to this change; versions move in the monthly check (TRD §6.1).
- **Small departures in the workflows:** CI's notes call passes `--changes ""` (no previous release to compare);
  `release.yml` deletes the decoded keystore (`rm -f`) as soon as signing ends; the `release` artifact is kept 90 days
  (`retention-days: 90`) so a failed publish can be inspected. Values for the notes are read one per line before `jq`
  or `notes`, so a failing command stops the step instead of passing an empty value.
- **The start-up check never pipes `adb` into `grep -q`:** under `pipefail`, `grep` stopping early can fail the
  pipeline and hide a match; outputs are captured into variables first. Its `EXIT` trap is set before the offline
  guard, so a refused run still saves its log.
- **The start-up check waits up to 60 s for the first frame** after the core starts: in CI run 47854125068 the core
  started 2 s after the open (it starts from the service) and the screen, read at once, did not show the app yet
  ("The app drew nothing"). A failure now also names what the screen showed, and every failure is a CI annotation,
  because the job log needs a sign-in.
