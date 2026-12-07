// Release decisions (change 008, TR-031): the version from a tag, the checks before a release, the notes, the size
// line and the signing-certificate comparison. Pure functions, tested by release.test.mjs; the workflows gather the
// facts (git, gh, apksigner) and call the CLI at the bottom. Node 24, no dependencies.
//
//   node scripts/release.mjs check --tag T --on-main true|false --ci-run R --releases FILE --key-set true|false
//   node scripts/release.mjs recheck --tag T --releases FILE
//   node scripts/release.mjs size --bytes N
//   node scripts/release.mjs same-cert --new FILE --previous FILE --previous-tag T
//   node scripts/release.mjs fingerprint --certs FILE
//   node scripts/release.mjs notes --version V --prerelease true|false --previous T --changes FILE --size-bytes N
//                                  --sha256 H --core-commit C --fingerprint F
//
// JSON (or a line of text) on stdout; a refusal prints its reason on stderr and exits 1.

import { readFileSync } from 'node:fs';

const TAG = /^v(0|[1-9]\d*)\.(0|[1-9]\d?)\.(0|[1-9]\d?)$/;
const MAX_VERSION_CODE = 2_100_000_000;
const NFR8_LIMIT_BYTES = 45_000_000;
const KEY_MISSING = 'The release key is not set up: see docs/releasing.md';

/** `vA.B.C` → `{name: "A.B.C", code: A*10000 + B*100 + C}` (TRD §9.3). */
export function parseTag(tag) {
  const match = TAG.exec(tag ?? '');
  const refusal = `Not a release tag: ${tag} (vMAJOR.MINOR.PATCH, no leading zeros, MINOR and PATCH 0-99)`;
  if (!match) throw new Error(refusal);
  const [major, minor, patch] = match.slice(1).map(Number);
  const code = major * 10000 + minor * 100 + patch;
  // Android needs a version code above 0 and at most 2,100,000,000.
  if (code < 1 || code > MAX_VERSION_CODE) throw new Error(refusal);
  return { name: `${major}.${minor}.${patch}`, code };
}

function tryParse(tag) {
  try {
    return parseTag(tag);
  } catch {
    return null;
  }
}

/** Published releases with a release tag, from `gh release list --json tagName,isDraft`, sorted by version code. */
export function published(releases) {
  return releases
    .filter((release) => !release.isDraft)
    .map((release) => ({ tag: release.tagName, parsed: tryParse(release.tagName) }))
    .filter((release) => release.parsed !== null)
    .map((release) => ({ tag: release.tag, code: release.parsed.code, name: release.parsed.name }))
    .sort((a, b) => a.code - b.code);
}

function refuseUnreleasedAndHigher(tag, version, releases) {
  const done = published(releases);
  if (done.some((release) => release.tag === tag)) throw new Error(`${tag} is already released`);
  const highest = done.at(-1);
  if (highest && version.code <= highest.code) {
    throw new Error(`${version.name} is not higher than ${highest.name}`);
  }
  return highest ? highest.tag : '';
}

/** The checks before a release is built, in the spec's order. */
export function checkTag({ tag, onMain, ciRun, releases, keySet }) {
  const version = parseTag(tag);
  if (!onMain) throw new Error(`${tag} is not on main`);
  if (!/^[1-9]\d*$/.test(String(ciRun ?? ''))) throw new Error('CI has not passed on main for this commit');
  const previous = refuseUnreleasedAndHigher(tag, version, releases);
  if (!keySet) throw new Error(KEY_MISSING);
  return { version: version.name, code: version.code, previous, prerelease: version.name.startsWith('0.') };
}

/** The two checks that can change while a release builds, repeated just before it is published. */
export function recheck({ tag, releases }) {
  refuseUnreleasedAndHigher(tag, parseTag(tag), releases);
}

function megabytes(bytes) {
  return (bytes / 1e6).toFixed(1);
}

/** The size line for the run summary and the notes (NFR-8; report only, owner 2026-12-06). */
export function sizeLine(bytes) {
  const over = bytes > NFR8_LIMIT_BYTES ? ' - over the NFR-8 limit' : '';
  return `Release APK: ${megabytes(bytes)} MB (NFR-8 limit 45 MB)${over}`;
}

/** The first signer's certificate SHA-256 from `apksigner verify --print-certs`. */
export function certDigest(text) {
  const match = /Signer #1 certificate SHA-256 digest: ([0-9a-fA-F]{64})/.exec(text ?? '');
  if (!match) throw new Error('No signer certificate found');
  return match[1].toLowerCase();
}

/** Refuses a release whose certificate differs from the previous release's (it could not install as an update). */
export function sameCert(newText, previousText, previousTag) {
  const digest = certDigest(newText);
  if (digest !== certDigest(previousText)) {
    throw new Error(`The signing certificate differs from ${previousTag}'s`);
  }
  return digest;
}

/** The release's title, pre-release flag, asset names and notes. */
export function buildNotes({ version, prerelease, previous, changes, sizeBytes, sha256, coreCommit, fingerprint }) {
  const head = previous ? (changes ?? '').trim() : 'First release';
  const body = [
    head,
    '',
    `Core: ${coreCommit}`,
    `Size: ${megabytes(sizeBytes)} MB`,
    `SHA-256: ${sha256}`,
    `Signing certificate SHA-256: ${fingerprint}`,
  ].join('\n');
  return {
    title: `ZapFast ${version}`,
    prerelease,
    assets: [`zapfast-${version}-arm64-v8a.apk`, 'SHA256SUMS', `zapfast-${version}-mapping.txt`],
    body,
  };
}

function options(args) {
  const out = {};
  for (let i = 0; i < args.length; i += 2) {
    if (!args[i].startsWith('--')) throw new Error(`Unexpected argument: ${args[i]}`);
    out[args[i].slice(2)] = args[i + 1] ?? '';
  }
  return out;
}

const read = (file) => readFileSync(file, 'utf8');
const readJson = (file) => JSON.parse(read(file));

function run([command, ...args]) {
  const o = options(args);
  switch (command) {
    case 'check':
      return checkTag({
        tag: o.tag,
        onMain: o['on-main'] === 'true',
        ciRun: o['ci-run'],
        releases: readJson(o.releases),
        keySet: o['key-set'] === 'true',
      });
    case 'recheck':
      recheck({ tag: o.tag, releases: readJson(o.releases) });
      return { ok: true };
    case 'size':
      return sizeLine(Number(o.bytes));
    case 'same-cert':
      return sameCert(read(o.new), read(o.previous), o['previous-tag']);
    case 'fingerprint':
      return certDigest(read(o.certs));
    case 'notes':
      return buildNotes({
        version: o.version,
        prerelease: o.prerelease === 'true',
        previous: o.previous,
        changes: o.changes ? read(o.changes) : '',
        sizeBytes: Number(o['size-bytes']),
        sha256: o.sha256,
        coreCommit: o['core-commit'],
        fingerprint: o.fingerprint,
      });
    default:
      throw new Error(`Unknown command: ${command}`);
  }
}

if (import.meta.main) {
  try {
    const result = run(process.argv.slice(2));
    console.log(typeof result === 'string' ? result : JSON.stringify(result, null, 2));
  } catch (error) {
    console.error(error.message);
    process.exit(1);
  }
}
