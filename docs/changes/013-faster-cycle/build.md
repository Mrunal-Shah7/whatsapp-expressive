# Build note: a faster cycle without fewer checks (TR-036)

Branch `chore/faster-cycle`, from `main` (`d7b56a7`). Built 2026-12-12. Merged as [PR 24](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/24) (merge `80ece6c`, 2026-12-12).

## Problem

Build-order item 6 (change 007, PR 18) took six days from its plan to its merge. Most of that was waiting, not work:

- six full Gradle runs of 15 to 30 minutes, each stopped by one or two compile or lint errors (change 007's
  `build.md`, "Found while building");
- three full core rebuilds in CI, about an hour each, because the pull request moved `core/zapfast` and each later
  push rebuilt it again;
- owner questions that arrived one at a time as each step reached them;
- item 9's documents could not start until item 7 had merged, and item 7's until item 6 had.

## Change

The owner chose four measures on 2026-12-12 ("Do 1,3,4,5"). Measure 1 (CI saves the built core from pull requests too)
is TR-037, change 014. This change writes the other three into `CLAUDE.md`:

- **Conventions, standing go-ahead** (measure 4): a task's own branch may be committed and pushed, its pull request
  opened, and merged once CI is fully green and the owner has accepted what the cycle asks for. It replaces "Do not
  commit or push unless the owner asks". Safety's list narrows "pushing" to anything other than a task's own branch.
  Tags, releases, Unlink and Relink, the release keystore and CI secrets still need the owner each time.
- **The cycle, step 8** (measure 4): owner questions for a document are asked together, in one message.
- **The cycle, step 10** (measure 3): while one item is built, a second session may write the next item's intent and
  spec, and its plan once what it builds on has merged. Documents only, no builds, every gate unchanged.
- **Resources and disk** (measure 5): compile, lint and test the changed modules first, and run the full commands once
  they are clean; an item's fork changes are decided in its plan and land in one fork pull request.

Also recorded here, with no change folder of their own:

- Item 6 (TR-030, change 007) merged as PR 18 (`d7b56a7`): triage state, build-order row, the index line, the handover.
- The owner approved the launcher icon (change 008, AC-13) on 2026-12-12.
- Build-order item 30 says `v1.1.0`, as PRD §13 and §14 do since 2026-12-07 (change 008).
- `docs/testing.md` names MCPier's two device servers: `scrcpy-mcp` (renamed from `android`) and the new `adb-mcp`.
  It lists which of adb-mcp's tools to use, which are off limits on the owner's phone, and which do not apply (owner,
  2026-12-12).

## How it was checked

- `node scripts/check-docs.mjs`: `docs: no findings`.
- No build: documents only.

## Not checked

- Whether the measures shorten the next item: item 7 (TR-038) is the first to run under them, with item 9's documents
  (TR-039) written alongside it.

## Way back

Revert the merge. `CLAUDE.md` returns to asking before every push and merge.
