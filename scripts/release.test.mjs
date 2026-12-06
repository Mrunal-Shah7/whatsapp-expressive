// Tests for scripts/release.mjs (change 008, plan "Test cases"). Run: node --test "scripts/*.test.mjs"

import assert from 'node:assert/strict';
import { test } from 'node:test';
import { buildNotes, certDigest, checkTag, parseTag, published, recheck, sameCert, sizeLine } from './release.mjs';

const released = (...tags) => tags.map((tagName) => ({ tagName, isDraft: false }));
const ok = { tag: 'v0.2.0', onMain: true, ciRun: '123', releases: released('v0.1.0'), keySet: true };
const certs = (digest) => `Signer #1 certificate DN: CN=ZapFast\nSigner #1 certificate SHA-256 digest: ${digest}\n`;
const A = 'a'.repeat(64);
const B = 'b'.repeat(64);

test('1. parseTag gives the version name and code', () => {
  assert.deepEqual(parseTag('v0.1.0'), { name: '0.1.0', code: 100 });
  assert.deepEqual(parseTag('v1.1.0'), { name: '1.1.0', code: 10100 });
  assert.equal(parseTag('v0.99.99').code, 9999);
  assert.equal(parseTag('v1.0.0').code, 10000);
  assert.equal(parseTag('v210000.0.0').code, 2_100_000_000);
});

test('1. parseTag refuses what is not a release tag', () => {
  for (const tag of ['v0.1', 'v0.1.0-rc1', '0.1.0', 'v0.01.0', 'v0.100.0', 'v0.0.0', 'v210001.0.0', '', undefined]) {
    assert.throws(() => parseTag(tag), /^Error: Not a release tag: /, String(tag));
  }
});

test('2. checkTag refuses each condition with its message', () => {
  assert.throws(() => checkTag({ ...ok, tag: 'v0.2' }), /Not a release tag: v0.2/);
  assert.throws(() => checkTag({ ...ok, onMain: false }), /^Error: v0.2.0 is not on main$/);
  assert.throws(() => checkTag({ ...ok, ciRun: '' }), /^Error: CI has not passed on main for this commit$/);
  assert.throws(() => checkTag({ ...ok, releases: released('v0.2.0') }), /^Error: v0.2.0 is already released$/);
  assert.throws(() => checkTag({ ...ok, releases: released('v0.3.0') }), /^Error: 0.2.0 is not higher than 0.3.0$/);
  assert.throws(() => checkTag({ ...ok, keySet: false }), /^Error: The release key is not set up: see docs\/releasing.md$/);
});

test('2. checkTag refuses the first failing condition when several fail', () => {
  assert.throws(() => checkTag({ ...ok, onMain: false, ciRun: '', keySet: false }), /is not on main/);
  assert.throws(() => checkTag({ ...ok, ciRun: '', keySet: false }), /CI has not passed/);
  assert.throws(() => checkTag({ ...ok, releases: released('v0.3.0'), keySet: false }), /is not higher/);
});

test('3. checkTag takes only a positive integer as a CI run', () => {
  for (const ciRun of ['', 'null', '0', 'abc', undefined]) {
    assert.throws(() => checkTag({ ...ok, ciRun }), /CI has not passed/, String(ciRun));
  }
  assert.equal(checkTag({ ...ok, ciRun: '123' }).code, 200);
});

test('4. drafts and other tags do not count as released', () => {
  const releases = [
    { tagName: 'v0.2.0', isDraft: true },
    { tagName: 'v0.9.0', isDraft: true },
    { tagName: 'nightly', isDraft: false },
    { tagName: 'v0.1.0', isDraft: false },
  ];
  assert.deepEqual(checkTag({ ...ok, releases }), { version: '0.2.0', code: 200, previous: 'v0.1.0', prerelease: true });
  assert.deepEqual(published(releases).map((release) => release.tag), ['v0.1.0']);
});

test('4. the version must be higher than every published one', () => {
  assert.throws(() => checkTag({ ...ok, tag: 'v0.1.0', releases: released('v0.0.9', 'v0.1.0') }), /already released/);
  assert.throws(() => checkTag({ ...ok, tag: 'v0.0.5', releases: released('v0.1.0') }), /0.0.5 is not higher than 0.1.0/);
  const result = checkTag({ ...ok, tag: 'v1.1.0', releases: released('v0.1.0', 'v0.3.2', 'v0.2.0') });
  assert.equal(result.previous, 'v0.3.2');
  assert.equal(result.prerelease, false);
  assert.equal(checkTag({ ...ok, tag: 'v0.1.0', releases: [] }).previous, '');
});

test('5. recheck refuses what was published while the release built', () => {
  assert.doesNotThrow(() => recheck({ tag: 'v0.2.0', releases: released('v0.1.0') }));
  assert.throws(() => recheck({ tag: 'v0.2.0', releases: released('v0.1.0', 'v0.2.0') }), /already released/);
  assert.throws(() => recheck({ tag: 'v0.2.0', releases: released('v0.3.0') }), /not higher than 0.3.0/);
});

test('6. sizeLine reports against NFR-8 and only marks what is over', () => {
  assert.equal(sizeLine(45_000_000), 'Release APK: 45.0 MB (NFR-8 limit 45 MB)');
  assert.equal(sizeLine(45_000_001), 'Release APK: 45.0 MB (NFR-8 limit 45 MB) - over the NFR-8 limit');
  assert.equal(sizeLine(41_234_567), 'Release APK: 41.2 MB (NFR-8 limit 45 MB)');
});

test('7. sameCert passes the same certificate and refuses another', () => {
  assert.equal(sameCert(certs(A), certs(A.toUpperCase()), 'v0.1.0'), A);
  assert.throws(() => sameCert(certs(A), certs(B), 'v0.1.0'), /^Error: The signing certificate differs from v0.1.0's$/);
  assert.throws(() => certDigest('Verifies\n'), /No signer certificate found/);
});

test('8. buildNotes for the first pre-release and a full release', () => {
  const facts = { sizeBytes: 41_234_567, sha256: 'c'.repeat(64), coreCommit: 'd'.repeat(40), fingerprint: A };
  const first = buildNotes({ ...facts, version: '0.1.0', prerelease: true, previous: '', changes: 'ignored' });
  assert.equal(first.title, 'ZapFast 0.1.0');
  assert.equal(first.prerelease, true);
  assert.deepEqual(first.assets, ['zapfast-0.1.0-arm64-v8a.apk', 'SHA256SUMS', 'zapfast-0.1.0-mapping.txt']);
  assert.match(first.body, /^First release\n/);
  assert.match(first.body, /\nSize: 41.2 MB\n/);
  assert.match(first.body, new RegExp(`\\nSigning certificate SHA-256: ${A}$`));
  const full = buildNotes({ ...facts, version: '1.1.0', prerelease: false, previous: 'v0.9.0', changes: '## Changes\n' });
  assert.equal(full.prerelease, false);
  assert.match(full.body, /^## Changes\n\nCore: d{40}\n/);
});
