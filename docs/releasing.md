# Releasing ZapFast

_The owner's steps for the release key, a release and the phones (change 008, TR-031). Claude prepares releases and
stops; only the owner makes the key, sets the secrets and pushes a `v*` tag (`CLAUDE.md`, Safety). How the pipeline
works: [system review 10](system-review/10-platform.md) and [spec 008](changes/008-release-pipeline/spec.md)._

## 1. Make the release key, once

The key is the app's identity: an APK signed with any other key cannot update the installed app, and uninstalling
loses the link and the archive (PRD R-10). Make it once, keep two offline copies, never put it in the repository.

In WSL (TRD §11.3: RSA 4096, 30 years):

```bash
keytool -genkeypair -keystore zapfast-release.p12 -storetype PKCS12 -alias zapfast \
  -keyalg RSA -keysize 4096 -validity 10950 -dname "CN=ZapFast"
```

Use one password for the store and the key (PKCS12 needs that). Copy `zapfast-release.p12` and the password to your
password manager and to an encrypted USB drive. Write down its fingerprint, the `SHA256:` line of:

```bash
keytool -list -v -keystore zapfast-release.p12 -alias zapfast
```

## 2. The `release` Environment and its secrets, once

On GitHub, in the repository's Settings:

1. **Environments → New environment** `release`.
2. **Deployment branches and tags:** Selected branches and tags → Add rule → Tag, `v*`.
3. **Required reviewers:** yourself (spec question 3: every release run waits for your approval).
4. **Environment secrets** (in `release`, not the repository's):
   - `ZAPFAST_KEYSTORE_B64`: the output of `base64 -w 0 zapfast-release.p12` (one line);
   - `ZAPFAST_KEYSTORE_PASSWORD`: the password;
   - `ZAPFAST_KEY_ALIAS`: `zapfast`;
   - `ZAPFAST_KEY_PASSWORD`: the same password.
5. **Secrets and variables → Actions → Variables → New repository variable** `RELEASE_KEY_READY` = `true`. Until it
   is `true`, every tag is refused with "The release key is not set up: see docs/releasing.md".

Delete the base64 text from your clipboard and shell history afterwards.

## 3. Cut a release

1. `main` is up to date and its last CI run passed (the release reuses that run's core build; tagging a commit
   without a passing CI run on `main` is refused).
2. Pick the next version: `v0.<minor>.<patch>` for pre-releases (the first is `v0.1.0`), `v1.1.0` for the first full
   release after the last build-order item (owner, 2026-12-06). It must be higher than every published release.
3. ```powershell
   git fetch origin
   git tag v0.1.0 origin/main
   git push origin v0.1.0
   ```
4. Approve the run when GitHub asks (Actions → release → Review deployments).
5. On the Releases page: `ZapFast <version>`, marked pre-release for `0.x`, with `zapfast-<version>-arm64-v8a.apk`,
   `SHA256SUMS` and `zapfast-<version>-mapping.txt`.

One tag at a time: runs queue one after another, and a third tag pushed while one runs and one waits cancels the
waiting one (re-run it from the Actions tab). If the run says the CI artifacts have expired (GitHub keeps them 90 days
by default), re-run CI on `main` from the Actions tab, then re-run the release.

A refused tag stays in the repository; delete it with `git push origin :refs/tags/<tag>` and `git tag -d <tag>`.

## 4. The first release

Compare the release notes' "Signing certificate SHA-256" with step 1's fingerprint: the notes print it in lowercase
without colons. From the second release on, the workflow refuses an APK whose certificate differs from the previous
release's.

## 5. Obtainium, once per phone

Releases go on the Moto Edge 40 Neo; debug builds stay on the OnePlus and the emulator until v1 (spec question 4): a
release and a debug build cannot replace each other without an uninstall, which deletes the link and the archive.

1. Install Obtainium.
2. **Add app** → `https://github.com/Mrunal-Shah7/whatsapp-expressive` (public: no token needed).
3. **Include prereleases:** on.
4. **Filter APKs by regular expression:** `arm64-v8a\.apk$`.
5. Install. Obtainium then offers each new release.

## 6. Check a download

In the folder holding the APK and `SHA256SUMS`:

```bash
sha256sum -c SHA256SUMS
```

`OK` means the file is the one the workflow built. It does not say who built it: the APK's signature does, and
Android checks it on every update.

## 7. A wrong release

There is no rollback: Android refuses a lower version over a higher one without an uninstall, which loses the link and
the archive (`LW-005`). Fix forward: merge the fix, then tag the next higher version.
