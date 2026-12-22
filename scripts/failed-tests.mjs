// Names each failed JVM test as a GitHub annotation, so a failure can be read without the job's log (change 023).
// Usage, from android/: node ../scripts/failed-tests.mjs
import { globSync, readFileSync } from 'node:fs';

const plain = (text) =>
  text.replace(/&#10;/g, ' ').replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&amp;/g, '&');

let failed = 0;
for (const file of globSync('**/build/test-results/**/TEST-*.xml')) {
  for (const [, attributes, body] of readFileSync(file, 'utf8').matchAll(/<testcase ([^>]*[^/])>([\s\S]*?)<\/testcase>/g)) {
    const failure = body.match(/<(?:failure|error)(?: message="([^"]*)")?/);
    if (!failure) continue;
    failed++;
    const name = (key) => attributes.match(new RegExp(`\\b${key}="([^"]*)"`))?.[1] ?? '?';
    const message = plain(failure[1] ?? 'no message').replace(/\s+/g, ' ').slice(0, 300);
    console.log(`::error title=Failed test::${name('classname').split('.').pop()}.${name('name')}: ${message}`);
  }
}
console.log(failed === 0 ? '::error title=No failed test::The results name no failed test: the test process crashed, or the step failed for another reason. See the log.' : `${failed} failed`);
