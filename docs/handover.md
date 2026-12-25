# Handover

_Where the work stopped and how to pick it up. Newest first; the next session reads "In progress" and the top
entry before anything else. This file keeps the latest five entries; older ones are in
[handover-archive.md](handover-archive.md)._

## In progress

_One line per open branch: `` `branch` `` (TR-nnn, change NNN): what is left. Added when the branch is cut,
removed after it merges._

- `feature/media-send-bridge` (TR-055, change 028): item 13, plan part 1 (agreed: owner, 2026-12-22): the core change in the
  fork (`feature/android-media-send`), then the bridge, then `feature/media-send-data`. Part 2, the screens, still needs its plan.
- `docs/042-video-calls-plan` (TR-076, change 042): intent and spec accepted and merged (owner, 2026-12-24, PRs 108 and 120; the call window and the camera-off start for item 31 included); plan part 1 agreed (owner, 2026-12-24, PR 129; yes to all six, EGM review done and its fixes applied); part 2 is written after part 1 is built and its frame copy benchmark passes on both phones. Documents only: built after item 25 and the UI overhaul (steps 3a and 3b), in the owner's own Claude Code session (owner, 2026-12-22). The merged branches `docs/042-video-calls-spec` and `docs/042-video-calls-plan` are left for the owner to delete.
- `docs/047-group-calls-tile-plan` (TR-075, change 047): intent accepted and merged (owner, 2026-12-24, PR 113; yes to all eleven, one fork change); spec accepted (owner, 2026-12-24, PR 119; EGM done, the fork change is the switch only); plan part 1 agreed (owner, 2026-12-24, PR 128; EGM done); part 2 (screens) after the UI overhaul. Documents only: built after items 25, 26 and 30, in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/044-settings-plan` (TR-072, change 044): intent accepted (owner, 2026-12-24, PR 110; yes to all fourteen, one fork change: a logout keeps the archive); spec accepted (owner, 2026-12-24, PR 117; yes to all five, EGM fixes accepted); plan part 1 agreed (owner, 2026-12-24, PR 126; yes to all five, EGM fixes accepted); part 2 after the UI overhaul. Documents only: built after the UI overhaul (steps 3b and 3c) and items 16 and 23, in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/043-export-plan-2` (TR-071, change 043): intent merged (PR 109); spec accepted (owner, 2026-12-24, PR 118); plan part 1 agreed (owner, 2026-12-24, PR 127); part 2 (screens) drafted on `docs/043-export-plan-2` (2026-12-25; eight questions taken as recommended under the owner's rule; EGM review next). The branches `docs/043-export-intent`, `docs/043-export-spec` and `docs/043-export-plan` are left for the owner to delete.
  Documents only: built after the UI overhaul, in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/045-polish-plan` (TR-073, change 045): item 29's intent accepted (owner, 2026-12-24, PR 107; yes to all twelve); spec accepted (owner, 2026-12-24, PR 115; EGM done); plan part 1 agreed (owner, 2026-12-24, PR 123). Documents only: built after the UI overhaul and items 17 to 28, in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/039-updates-plan` (TR-067, change 039): intent accepted and merged (owner, 2026-12-23, PR 93; yes to all twelve, one fork change); spec accepted (owner, 2026-12-24, PR 96; EGM review run, 0 blockers, three review questions answered yes); plan part 1 (data and core) agreed (owner, 2026-12-24, PR 111; yes to all six answers, EGM review run, 3 blockers fixed); part 2 (screens) written after the UI overhaul. Documents only: built after the overhaul, in the owner's own Claude Code session.
  Documents only: built after the UI overhaul (steps 3a and 3b), in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/040-voice-calls-plan-2` (TR-068, change 040): intent accepted (owner, 2026-12-22, PR 94); spec accepted (owner, 2026-12-24, PR 98; EGM done; video calls ring on the phone only until item 26); plan part 1 agreed (owner, 2026-12-24, PR 112; data and core, no screens); two fork pull requests. Plan
  part 2 (the screens) agreed (owner, 2026-12-25, PR 151; twelve questions answered as recommended under the owner's
  rule; two EGM rounds). Documents only: built in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/038-privacy-plan` (TR-066, change 038): intent accepted (owner, 2026-12-22, PR 95); spec accepted (owner,
  2026-12-24, PR 97); plan part 1 agreed (owner, 2026-12-24, PR 122; EGM review applied); the TRD correction merged (PR 114). Documents only: built after the UI overhaul (steps 3a and
  3b), in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/037-groups-plan` (TR-065, change 037): intent accepted (owner, 2026-12-22, PR 92; yes to all thirteen); spec accepted (owner, 2026-12-24, PR 99; yes to all seven, EGM review fixes applied, four extras cut). Plan part 1 agreed (owner, 2026-12-24, PR 121; yes to all four, EGM review fixes applied, the
  real-account check moved to part 2, the desktop unchanged); part 2 (screens) after the UI overhaul. The merged branches `docs/037-groups-intent` and `docs/037-groups-spec` are left for the owner to delete. Documents only: built after the UI overhaul and item 21, in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/036-contacts-plan` (TR-063, change 036): intent accepted (owner, 2026-12-22, PR 79; one fork change, for a contact's About); spec drafted, three answers recorded, EGM done; spec accepted (owner, 2026-12-22, PR 80); plan part 1 drafted, EGM review done and its fixes applied, agreed (owner, 2026-12-22, PR 89); part 2 (screens) after steps 3a and 3b. Documents
  only: built after the UI overhaul (steps 3a and 3b), in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/035-rich-messages-plan-2` (TR-062, change 035): intent and spec merged (PRs 77 and 82); plan part 1 drafted
  (the fork's send-contact and card reader, the bridge, the data side; no screens), the owner's yes to its five
  questions; EGM review done, the owner's yes to two more fork edits, fixes made; plan part 1 agreed (PR 86). Plan
  part 2 (the screens) on `docs/035-rich-messages-plan-2`: the owner's yes to its five questions, two EGM passes with
  the device-test set added, agreed (owner, 2026-12-25, PR 143). Documents only: built in the owner's own Claude Code
  session (owner, 2026-12-22); step 6 and 7 wait for item 13's part 2.
- `docs/034-expressions-plan-2` (TR-061, change 034): intent accepted (owner, 2026-12-22, PR 78); the spec is
  accepted (PR 81); plan part 1 agreed (owner, 2026-12-22, PR 87); part 2 (screens) agreed (owner, 2026-12-25, PR 146;
  yes to all five, EGM review and a re-audit fixed). Part 1 is built first; part 2's panel and keyboard wait for item
  13's part 2. Documents only: built after overhaul step 3a, in the
  owner's own Claude Code session (owner, 2026-12-22).
- `docs/031-notifications-plan` (TR-058, change 031): intent and spec accepted (owner, 2026-12-22, PRs 63 and 67);
  plan part 1 agreed (owner, 2026-12-22, PR 76); part 2 agreed (owner, 2026-12-25, PR 142); build after item 15's part 2 merges, in the owner's own session. Documents only: built after the overhaul and item 15, in the owner's own Claude Code session
  (owner, 2026-12-22).
- `docs/033-search-starred-plan-2` (TR-060, change 033): the intent and spec are accepted (owner, 2026-12-22,
  PRs 64 and 65); plan part 1 (the non-screen work) agreed (owner, 2026-12-22, PR 71); part 2 (the screens)
  drafted on the overhaul as merged (2026-12-25), EGM-reviewed and agreed (owner, 2026-12-25, PR 147).
  Documents only: built after items 15 and 17 and part 1, in the owner's own Claude Code session (owner,
  2026-12-22).
- `docs/032-chat-list-actions-plan-2` (TR-059, change 032): intent and spec accepted (owner, 2026-12-22, PRs 62 and 66; no fork change; the new-chat button moves to item 21); plan part 1 drafted, EGM review done and its fixes applied (owner, 2026-12-22), agreed (owner, 2026-12-22, PR 72); part 2 (screens) agreed (owner, 2026-12-25, PR 144; two EGM rounds, fixes applied). Documents
  only: built after the UI overhaul (step 3b), in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/030-share-links-plan` (TR-057, change 030): the intent and spec are accepted (owner, 2026-12-22, PRs 52 and
  57); plan part 1 (the non-screen work) agreed (owner, 2026-12-22, PR 60). Documents only: built after the overhaul
  is done and item 13 merges, in the owner's own Claude Code session (owner, 2026-12-22).
- `docs/029-voice-notes-plan` (TR-056, change 029): intent (PR 53) and spec (PR 56) accepted and merged; plan part 1
  agreed (owner, 2026-12-22, PR 59); part 2 (the screens) is written after steps 3a and 3b merge. Documents only: nothing is built in this environment;
  building starts after the UI overhaul (steps 2b, 3a, 3b) and item 13's part 1 (owner, 2026-12-22).

## 2026-12-25 - item 11 merged: forward, pins, message info (TR-049, change 022, PR 137, PR 138)

- **Done** (merged as PR 137, `7965bde`, and PR 138, `7ba31cc`; fork PR 9): forward to up to five chats, from a selection and
  from the viewer; pins with banner, list and notices; message info; a message that surely failed is deleted on this phone
  alone; a refused reaction says so ([build note](changes/022-message-actions/build.md)). Before it TR-078, the crash on a call
  (PR 135). Built overnight on the owner's word to go on with the recommended options.
- **Left for the owner:** a look at the new screens and at the choices marked "(night)" in the plan; a forward to and from the
  contact chat (CNV-25); message info with one person and in a group the owner names (CNV-27).
- **Next:** item 13, sending photos, videos and documents (change 028): the fork change first.
- **Still running:** item 13, in the same session.
- **Settings changed and not put back:** none. The OnePlus has this change's release build, signed with the debug key and
  compiled; it is still linked. Nothing of the run is left in "You".
- **Slowed down by:**
  - A test that never came to rest held the machine for 30 minutes before it was stopped: a waiting message makes the
    screen's clock tick.
  - The review found what no test had asked: what a second quick tap does on a screen that is leaving.

## 2026-12-24 - item 11 part 1 merged: message actions (TR-049, change 022, PR 132, PR 133)

- **Done** (merged as PR 132, `8e4f322`, and PR 133, `b6461ef`): a long press selects messages; react, reply, edit, copy,
  Select text, star and delete; a quote goes to its message; Reply, star and Delete in the photo and video viewer ([build
  note](changes/022-message-actions/build.md)). The owner accepted the screens. The run on the OnePlus in "You" and the
  named contact chat found two faults, both fixed. Documents: PR 74 and PR 131.
- **Left for the owner:** nothing to decide. TalkBack on the phone was not tried.
- **Next:** TR-078 first, on the owner's word (2026-12-24): ZapFast crashes when a WhatsApp call comes in. It needs a change
  in the fork. Then the plan of item 11 part 2: forward, pins, message info, a delete of a "Not sent" message that stays on
  the phone, and a reported failed reaction.
- **Still running:** TR-078's checks, in the same session.
- **Settings changed and not put back:** none. The OnePlus has this change's release build, signed with the debug key and
  compiled; it is still linked. Three "You deleted this message" rows from the run stay, one in "You" and two in the contact
  chat.
- **Slowed down by:**
  - Item 11's intent and spec sat in open pull requests while `main` said "not started"; they were found late.
  - Two viewer tests waited on a real player and failed by timing; each cost a full run.
  - A WhatsApp call during the run crashed ZapFast and sent the next taps to the home screen. The run's taps now do nothing
    unless ZapFast is in front.

## 2026-12-24 - overhaul step 3c merged, the overhaul is done (TR-054, change 027, PR 125)

- **Done** (merged as PR 125, `7ec96e7`): on Welcome, Permissions, Link and "You're linked" the buttons and large shapes
  answer a finger, screens slide or fade and take no tap meanwhile, the pairing code is whole at every font size, and the
  end of the first sync is felt ([build note](changes/027-expressive-onboarding/build.md)). With it every step of the
  expressive overhaul (change 020) is merged. Before it, "Get code" after a changed number was fixed (TR-069, change
  041, PR 103).
- **Left for the owner:** trying the made-up screens by hand, and the recordings on the phone with the USB cable; both were
  put off, and the owner accepted from pictures and a film. The next real linking is the first proof that it still works.
- **Next:** item 11 (message actions) waits for the owner's word. Open from this step: TR-070 (two code requests at once)
  and TR-077 (a rare crash in Navigation).
- **Still running:** nothing. Gradle stopped.
- **Settings changed and not put back:** none. The OnePlus has the normal release build of this change, signed with the
  debug key and compiled; it is still linked.
- **Slowed down by:**
  - Other sessions merged documents while a pull request waited, and the shared status files collided four times. A code
    pull request now leaves them alone; the status lines go into the records pull request.
  - One of CI's emulators stopped answering; the job had to run again.
  - Navigation's transition does not say when a move has ended in every case. Trials before the plan found it.

## 2026-12-23 - overhaul step 3b merged: the expressive chat list and tabs (TR-053, change 026, PR 100)

- **Done** (merged as PR 100, `c62fe69`): unread chats have heavier names and times, a row gives under the finger, a chat
  with a new message glides to its place while the list stays where it should, tabs fade through each other, and the
  list is right in the first frame on coming back ([build note](changes/026-expressive-chat-list/build.md)). The owner
  accepted all. Documents: PR 88, 90 and 91.
- **Left for the owner:** nothing. If the glide feels restless in busy groups, it can go and the rest stays (spec).
- **Next:** step 3c (TR-054, change 027), the onboarding screens, the last step of the overhaul; it needs its intent. It
  also takes the squeezed "Refreshes in" chip at 200 % font and the emphasized label of the primary buttons. Item 11
  waits for the owner's word.
- **Still running:** nothing. Gradle stopped.
- **Settings changed and not put back:** none. The OnePlus has the release build of this change, signed with the debug
  key and compiled; it has no sample host.
- **Slowed down by:**
  - An adb event pauses the sample host, so the first recordings showed no glide at all: the change counted as "while
    away". The host now waits until it is on screen.
  - Two new tests passed with the fault still there, because the made-up rows looked alike. A test for something drawn is
    run once without the fix.
  - Three flaws showed only in the recordings or to the verifier, not in the first tests.

## 2026-12-22 - overhaul step 3a merged: the expressive conversation (TR-052, change 025, PR 83)

- **Done** (merged as PR 83, `e4d89d6`): new messages rise, reactions pop on every change, the back, jump and send buttons
  answer a press, the message box's cards grow and fold, a chat comes from the side and follows the back gesture, and a
  failed message is felt once ([build note](changes/025-expressive-conversation/build.md)). The owner accepted the buzz and
  closed the step. Documents: PR 70, 73 and 75.
- **Left for the owner:** deleting "ZapFast test 1" and "ZapFast test 2" from "You".
- **Next:** step 3b (TR-053, change 026), the chat list and tabs, which needs its intent. Item 11 waits for the owner's word.
  The lag next to WhatsApp (TR-064) is explained and closed, 2026-12-23: the fresh install was not compiled; compiled, the
  owner finds it smooth. Compile after every install ([testing.md](testing.md)).
- **Still running:** nothing. Gradle stopped.
- **Settings changed and not put back:** the phone's three animation speeds are written as 1, at the owner's request (one was
  unset before). The OnePlus has the release build of this change, signed with the debug key and compiled; it has
  no sample host.
- **Slowed down by:**
  - The owner judged smoothness on a debug build, which drops a fifth of its frames; the release build drops none in the chat
    list. Builds given to the owner to judge motion should be release builds.
  - The recording script deleted the animation setting instead of writing 1, and probably left other apps without
    animations. A setting is put back as a value, never deleted.
  - The scroll script tapped a fixed place on the real chat list; the branch's review stopped it. Scripts find their target by
    name and check what opened.
  - Recordings showed what tests had not: messages sliding over each other for a moment.
  - The session that watched CI is gone; its results are now read by hand.

