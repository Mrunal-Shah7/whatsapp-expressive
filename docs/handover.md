# Handover

_Where the work stopped and how to pick it up. Newest first; the next session reads "In progress" and the top
entry before anything else. This file keeps the latest five entries; older ones are in
[handover-archive.md](handover-archive.md)._

## In progress

_One line per open branch: `` `branch` `` (TR-nnn, change NNN): what is left. Added when the branch is cut,
removed after it merges._

- `docs/036-contacts-intent` (TR-063, change 036): intent accepted (owner, 2026-12-22, PR 79; one fork change, for a contact's About); the spec is next. Documents
  only: built after the UI overhaul (steps 3a and 3b), in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/035-rich-messages-spec` (TR-062, change 035): intent accepted (owner, 2026-12-22, PR 77) with the owner's nine
  answers; spec drafted, owner said yes to its four questions; PRD 1.0.7, TRD 1.0.9 and DESIGN SendLocation edited; EGM review done, owner said yes to its two fork questions (the core checks contact numbers in send-contact and reads received cards), fixes made; spec accepted (owner, 2026-12-22, PR 82); plan part 1 next. Documents only: built after the UI overhaul (step 3a), in the owner's own Claude Code
  session (owner, 2026-12-22).
- `docs/034-expressions-intent` (TR-061, change 034): intent accepted (owner, 2026-12-22, PR 78); the spec
  is next. Documents only: built after overhaul step 3a, in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/025-plan` (TR-052, change 025): step 3a's intent and spec are accepted (owner, 2026-12-22, PR 70); the plan
  is agreed (PR 75); building on `feature/expressive-conversation`.
- `docs/031-notifications-plan` (TR-058, change 031): intent and spec accepted (owner, 2026-12-22, PRs 63 and 67);
  plan part 1 agreed (owner, 2026-12-22, PR 76); part 2 after the overhaul. Documents only: built after the overhaul and item 15, in the owner's own Claude Code session
  (owner, 2026-12-22).
- `docs/033-search-starred-plan` (TR-060, change 033): the intent and spec are accepted (owner, 2026-12-22,
  PRs 64 and 65); plan part 1 (the non-screen work) agreed (owner, 2026-12-22, PR 71); part 2 (the screens)
  after overhaul steps 3a and 3b. Documents only: built after the UI overhaul, in the owner's own Claude Code
  session (owner, 2026-12-22).
- `docs/032-chat-list-actions-plan` (TR-059, change 032): intent and spec accepted (owner, 2026-12-22, PRs 62 and 66; no fork change; the new-chat button moves to item 21); plan part 1 drafted, EGM review done and its fixes applied (owner, 2026-12-22), agreed (owner, 2026-12-22, PR 72); part 2 (screens) written after step 3b merges. Documents
  only: built after the UI overhaul (step 3b), in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/030-share-links-plan` (TR-057, change 030): the intent and spec are accepted (owner, 2026-12-22, PRs 52 and
  57); plan part 1 (the non-screen work) agreed (owner, 2026-12-22, PR 60). Documents only: built after the overhaul
  is done and item 13 merges, in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/029-voice-notes-plan` (TR-056, change 029): intent (PR 53) and spec (PR 56) accepted and merged; plan part 1
  agreed (owner, 2026-12-22, PR 59); part 2 (the screens) is written after steps 3a and 3b merge. Documents only: nothing is built in this environment;
  building starts after the UI overhaul (steps 2b, 3a, 3b) and item 13's part 1 (owner, 2026-12-22).
- `docs/028-media-send-plan` (TR-055, change 028): intent and spec merged (PRs 50, 51); plan part 1 (fork change,
  bridge, upload queue, preparation, save and share) agreed (owner, 2026-12-22, PR 58);
  part 2 (the screens) is written after step 3a merges. Nothing is built until the UI overhaul is done, in the
  owner's own session (owner, 2026-12-22). Needs one fork PR, from the owner's computer.

## 2026-12-22 - overhaul step 2b merged: vivid colours and the contrast outline (TR-051, change 024, PR 61)

- **Done** (merged as PR 61, `74a13af`): ZapFast builds its own vivid colours from the phone's accent, and outlines its
  floating surfaces at raised contrast; a stronger time line, and read ticks that stand out in own bubbles ([build
  note](changes/024-scheme-and-contrast/build.md)). The owner accepted the colours from pictures. Documents: PR 49, 54, 55.
- **Left for the owner:** trying the colours in daily use; the calm style is a small change if they are too strong.
- **Next:** step 3a (TR-052, change 025), on the owner's word. Item 11, message actions, is on hold (owner, 2026-12-22): its
  draft intent waits in PR 69. The OnePlus has the merged build.
- **Still running:** nothing. Gradle stopped.
- **Settings changed and not put back:** none; contrast, dark mode and the accent were read back.
- **Slowed down by:**
  - The two ticks came to look alike through a value the spec itself set; only the verifier compared them. A spec that
    changes one of two colours told apart by eye needs a criterion on the pair.
  - Documents merged to main four times while the pull request was open; each conflicted in the same two status lines, and
    GitHub runs no checks on a conflict. A build branch now leaves those lines to its records pull request.
  - `PlayerPageTest.anUnplayableVideoOffersOpenWith` failed once and never again.

## 2026-12-22 - overhaul step 2a merged: the M3 Expressive foundation (TR-050, change 023, PR 47)

- **Done** (merged as PR 47, `01b59cf`): three motion speeds, buttons that spring on press, the Link tabs as a group,
  haptics played by the components, a smooth collapsing title, two screen transitions for later steps, and a debug-only
  sample host on made-up chats ([build note](changes/023-expressive-foundation/build.md)). The owner kept material3
  1.5.0 and accepted the recordings, the changed images and every haptic. Documents: PR 43, 45 and 46.
- **Left for the owner:** nothing.
- **Next:** step 2b (TR-051, change 024): the vibrant colours from the system accent, and the contrast outline. It
  needs its intent. The OnePlus still has the build from before the last two fixes (the collapsed bar at 200 % font,
  the linked haptic only on screen): look at both at the next phone run.
- **Still running:** nothing. Gradle stopped.
- **Settings changed and not put back:** none; the phone's were read back.
- **Slowed down by:**
  - CI's `app` test process aborted twice on Linux and never here; its log needs a GitHub sign-in. CI now names failed
    tests in its annotations.
  - Two new screenshots showed the wrong moment and still passed; the verifier found them by comparing files.
  - The usage limit stopped the session once.

## 2026-12-22 - item 12 merged: media receive and viewer (TR-043, change 019, PR 38)

- **Done** (merged as PR 38, `818548d`): photos, videos, GIFs and documents in a conversation, with automatic
  downloads, progress, cancel and retry; the album viewer; the player with picture-in-picture. Fork PR 7 (`f3e6f0b`)
  makes a cancel stop the transfer. See [build note 019](changes/019-media-receive/build.md). The review's 9
  Important findings are fixed; the owner accepted the screenshots. The second phone run
  ([log](runs/2026-12-22-019-media-receive.md)) found that the sound played on after the picture-in-picture window
  was closed; fixed with a test.
- **Left for the owner:** (`~/src/zapfast-fork/target` in WSL stays: the owner chose to keep it.) A photo and a
  captioned video meant for the phone run had not reached ZapFast's "You" chat by 09:46 while it showed "Connected": if
  WhatsApp itself shows them there, open a triage line for the sync.
- **Next:** step 2a's intent (TR-050, change 023), which brings this item's screens up with the rest. At the next phone
  run, the build note's "Not checked": the caption sheet, documents, GIFs, mobile data, a call during a video, TalkBack.
- **Still running:** nothing. Gradle stopped.
- **Settings changed and not put back:** the owner's WireGuard VPN, switched off for the device tests of 2026-12-21,
  is the owner's to switch on again.
- **Slowed down by:**
  - The first build note claimed more than was built: the caption sheet and about 25 planned tests were missing until
    the verifier compared the branch with the spec and plan. The `build-note` skill already asks for that run.
  - A cancelled download went on in the core, which only the phone showed; it needed a second fork pull request.
  - A damaged file system on drive D:, which holds WSL's disk, stopped the Rust builds until the owner repaired it.
  - Maven Central answered 429 to one CI release build; a later run passed.

## 2026-12-18 - change 020 step 1 merged: DESIGN.md v1.1 (TR-045, PR 40, PR 41)

- **Done:** the M3 Expressive audit, intent and spec of change 020 merged as PR 40 (`0d64808`); DESIGN.md v1.1
  and PRD §10.2, §10.5 merged as PR 41 (`a3bfd36`), the owner's `DESIGN: …` review. The spec's EGM review found
  1 blocker, 12 major, 3 nit: 14 fixed, 2 answered by the owner (the PRD wording; the landscape rail deferred).
  Steps 2a to 3c have triage lines: TR-050 (change 023, foundation), TR-051 (024, scheme and contrast), TR-052
  (025, conversation and composer), TR-053 (026, chat list and shell), TR-054 (027, onboarding). TR-049 and change
  022 are kept for item 11. TR-045 is closed.
- **Left for the owner:** nothing.
- **Next:** step 2a's intent (TR-050, change 023). Item 12 (media receive, TR-043) is finished first, before step 2a
  (owner, 2026-12-18); step 2a then brings its screens up with the rest. TR-047 and TR-048 stay open.
- **Still running:** nothing. No builds were run.
- **Settings changed and not put back:** none.
- **Slowed down by:**
  - Five API reference pages returned 404; the API names were checked from the cached material3 1.5.0 classes
    instead.
  - Two of the spec's API names were wrong until that check.

## 2026-12-17 - the conversation's name and date pills fixed (TR-046, change 021, PR 37)

- **Done** (merged as PR 37, `3b8095f`): the conversation's top-bar name and back arrow draw in `onSurface` (the
  theme now provides `onSurface` as the content colour, so no uncoloured text is black on any screen), and the next
  day's date pill pushes the pinned one up instead of sliding under it. See
  [build note 021](changes/021-conversation-name-and-pills/build.md). Each fix has a test that failed first.
  Walked on the OnePlus in the owner's "You" chat, in dark and light, scrolling both ways: both hold.
- **Left for the owner:** nothing.
- **Next:** two problems met on the way to the phone check, triaged as open. TR-047: the app had come unlinked on
  the OnePlus before this build went on (its account folder last changed 2026-12-15 04:47; the owner relinked by QR
  on 2026-12-17; cause not yet known). TR-048: opened while the phone is locked, the link screen stays on
  "Starting…" after unlocking until the app is opened again (the service stops itself as "not linked and not on
  screen").
- **Still running:** nothing. Gradle stopped after the debug build.
- **Settings changed and not put back:** none (the phone's dark mode was switched off for the light check and back
  on).
- **Slowed down by:**
  - The phone had come unlinked, so the walkthrough waited for the owner to relink.
  - `gh` is not installed: the pull request was opened and merged through MCPier's GitHub, so the app could not
    bind it, and the merge was first passed to two sessions that do not own it.
