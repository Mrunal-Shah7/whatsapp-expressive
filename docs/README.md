# ZapFast for Android docs

_Index. Start with the [system map](system-map.md), then [handover.md](handover.md) for where the work stopped.
How the cycle works and every format: [../SDLC-GUIDE.md](../SDLC-GUIDE.md)._

## How the pieces fit

| File or folder | Holds | Written when |
|---|---|---|
| `../CLAUDE.md` | The rules every session follows | A rule is learned or stops applying |
| [../SDLC-GUIDE.md](../SDLC-GUIDE.md) | The cycle, the formats, the rules for changing them | The way of working changes |
| [../REVIEW.md](../REVIEW.md) | How pull requests are reviewed | Monthly tuning |
| [system-map.md](system-map.md) | Profile, parts, data, running, testing, deploying | Any of those changes |
| [triage.md](triage.md) | Every incoming task, sorted | Before any work |
| [changes/](changes/) | One folder per change: intent, spec, plan, build note | As the change moves through the cycle |
| [system-review/](system-review/README.md) | How each module behaves: the source of truth | Before and with every change to the module |
| [system-review/checklists/](system-review/checklists/README.md) | Hands-on test scripts | With the review; when a row is missing |
| [testing.md](testing.md) | How hands-on checks are done | The tools or setup change |
| [runs/](runs/README.md) | One log per checklist run | After each run |
| [lessons.md](lessons.md) | What real use taught, and the rule from each | After a production incident is fixed |
| [handover.md](handover.md) | Open branches and the latest five sessions | A branch is cut or merges; every session's end |
| [handover-archive.md](handover-archive.md) | Older handover entries | handover.md passes five entries |
| `reference/` | Longer background: architecture, data model, API summary | They drift from the code |
| `../scripts/check-docs.mjs` | Checks the docs against each other and git | A check is wrong or missing |

## Product documents

_The documents the product started from (PRD, TRD, design documents and files). They say what is intended until
a change is built; then its system review says what is true. They are the owner's: changed only on the owner's
word (SDLC-GUIDE.md, 7.18). Delete this section if the project has none._

| Document | What it is | Owner | Last agreed | EGM review |
|---|---|---|---|---|
| [../PRD.md](../PRD.md) | Product requirements v1.0: what and why; requirement IDs `F-*`, `NFR-*`, decisions `D-*` | Owner | 2026-11-29 (v1.0.2, after the EGM fixes and the setup answers) | product 2026-11-29: 2 blocker, 24 major, 60 nit; 15 fixed, 2 contested, 11 escalated, 56 declined |
| [../TRD.md](../TRD.md) | Technical requirements v1.0: how; decisions `TRD T-*`, risks `TRD TR-*` | Owner | 2026-11-29 (v1.0.2, after the EGM fixes and the setup answers) | product 2026-11-29: 3 blocker, 34 major, 70 nit; 20 fixed, 10 contested, 8 escalated, 60 declined |
| [design/DESIGN.md](design/DESIGN.md) | Design specification v1.0: tokens, components, per-screen specs. Its §1.2 sets precedence: PRD behaviour, then the PNGs, then DESIGN.md, then the HTML | Owner | 2026-11-29 (Settings, Appearance, VoiceCall and Updates text amended on the owner's answers; the Settings and Appearance PNGs predate them, see §14) | not reviewed (reviewers check text, not images; read as context for the PRD and TRD reviews) |
| [design/](design/DESIGN.md) | 61 screens as `screens/<Name>-{dark,light}.png` plus `00-Design-language.png`; `html/` reference renders (`html/index.html` is the gallery); `source/` canvas files, archive only | Owner | 2026-11-29 | — |

Moved on 2026-11-29 with the owner's agreement: `design/` → `docs/design/` (`git mv`, whole folder), as
DESIGN.md §1.1 expects. PRD.md and TRD.md stay at the root, as TRD §3 shows.

## Build order

_New projects only: the PRD split into features, in the order they will be built. Each gets its triage line and
change folder when work on it starts. Delete this section once every item is merged, or if the project started
from code._

Agreed with the owner on 2026-11-29. Items 2 and 3 are the PRD's M0 spike; the rest follow its milestones (M1 to
M8), with the release pipeline brought forward so pre-releases can be installed from M1. Modules are the numbers in
[system-review/](system-review/README.md).

Requirements added on 2026-11-29 (TR-012, TR-015) belong to these items: F-CHL-12 → 18; F-CHL-13 → 13; F-CHL-14 → 7;
F-MED-12 → 12; F-UPD-5 → 24; F-CAL-11–13 → 25; F-NOT-11 → 16; F-SEC-9 → 28; F-SET-12–13 → 28; F-CON-4 → 21.

| # | Feature | From | Modules | Needs | Triage | State |
|---|---|---|---|---|---|---|
| 1 | Scaffold: repository layout, Gradle modules and build-logic, Rust workspace, lint, format and test commands, one passing test, CI skeleton | TRD §3, §6.1, §9, §11.1 | 10 | — | TR-002 | merged (PR 2) |
| 2 | Core fork `android-core`: feature `core`, module and command gating, seams, builds for aarch64-linux-android | PRD D-06, §13 M0; TRD §4, §15 TR-1–3 | 10 | 1 | TR-024 | merged (PR 5) |
| 3 | FFI bridge minimum: `ZapCore` start and shutdown, `EventSink`, Keystore `SecretStore`, bindings generation, `CoreBridge`; the app shows `LinkStatus` | PRD §13 M0; TRD §5, §6.3, §12.2, §15 M0 done list | 10 | 2 | TR-025 | merged (PR 7) |
| 4 | Design-system foundation: `ZapTheme`, dynamic colour and AMOLED, Roboto Flex, shapes and morphs, motion, haptics, floating nav bar, Roborazzi set-up | PRD §10; TRD §8; DESIGN §2–§9, `00-Design-language` | 10 | 1 | TR-027 | merged (PR 10) |
| 5 | Connection foreground service: start on boot and update, network monitor, reconnect, watchdog, minimal notification | PRD F-NOT-1/2, D-12; TRD §6.3, §7.2 | 08 | 3 | TR-028 | merged (PR 12) |
| 6 | Onboarding and linking: welcome, permissions, pairing code, QR, live link status, sync progress | PRD §9.1 F-ONB-1–7, §11.1; DESIGN Welcome to Syncing; also item 5's OnePlus checks (spec 006 AC-2, AC-5, AC-12 to AC-19) | 01 | 3, 4, 5 | TR-030 | merged (PR 18) |
| 7 | Chat list read-only: rows, pinned first, connection subtitle, top-level navigation shell | PRD F-CHL-1/2/9, §8, §11.2; DESIGN Chats | 02 | 4, 6 | TR-038 | merged (PR 28) |
| 8 | Release pipeline: signed arm64 APK on tag, checksums, GitHub pre-release, Obtainium | PRD D-13, §13; TRD §9.3, §11.2, §11.3 | 10 | 1 | TR-031 | merged (PR 16) |
| 9 | Conversation reading: bubbles, formatting, quotes, history paging, date pills, system messages, receipts, presence | PRD F-CNV-1–9/12/14, §11.3; DESIGN Conv, ConvGroup | 03 | 7 | TR-039 | merged (PR 33) |
| 10 | Composer and text sending: pill, mic↔send morph, reply, edit, drafts, composing presence, pending and failed, link preview | PRD F-CMP-1–4/6/9–11, F-CNV-5; DESIGN Conv, ComposerReply | 03 | 9 | TR-042 | merged (PR 35) |
| 11 | Message actions: reactions, selection, copy, forward, star, pin, delete, message info | PRD F-ACT-1–3, F-CNV-3/4/10; DESIGN ConvSelect, Forward, MessageInfo | 03 | 10 | — | not started |
| 12 | Media receive and viewer: inline images and video, documents, auto-download, viewer, video player, GIF-MP4, progress | PRD F-MED-1–7/11, §11.8; DESIGN Viewer, VideoPlayer | 04 | 9 | TR-043 | merged (PR 38) |
| 13 | Media send: attach sheet, photo picker, documents, camera, send preview, clipboard and keyboard images, save and share | PRD F-CMP-7/8/12, F-ACT-4; DESIGN AttachSheet, SendPreview | 04 | 10, 12 | TR-055 | building |
| 14 | Voice notes: hold to record, lock, preview, playback with waveform and speed, autoplay, proximity, mini player | PRD §9.7 F-VOI-*; DESIGN VoiceRec, Conv | 04 | 10, 12 | TR-056 | building |
| 15 | Share target, deep links (`wa.me`, `whatsapp://`, invite links), launcher shortcuts | PRD F-SYS-2–4; TRD §7.7 | 08 | 13 | TR-057 | plan |
| 16 | Message notifications: MessagingStyle, inline reply, mark read, withdrawal on read, channels, conversation shortcuts, badge | PRD F-NOT-3–10; TRD §7.3; DESIGN SystemNotifs | 08 | 5, 10 | TR-058 | plan |
| 17 | Chat-list actions and organization: selection toolbar, swipe, pin, mute, archive and Archived, favorites, filters, labels, drafts, clear and delete chat, FAB menu | PRD F-CHL-3/5–8/10/11, F-ORG-3–6; DESIGN ChatsSelect, ChatsFab, Archived, Labels | 02 | 7 | TR-059 | spec |
| 18 | Search and starred: global search with message hits, in-chat search, starred messages | PRD F-CHL-4, F-ORG-1/2; DESIGN ChatsSearch, ChatSearch, Starred | 02 | 9 | TR-060 | plan |
| 19 | Emoji, stickers and GIFs: expression panel, sticker packs, maker, GIF search; round video, motion photos | PRD §9.8 F-STK-*, F-MED-8/10; DESIGN EmojiPanel, StickerPanel, GifPanel | 04 | 10, 12 | TR-061 | spec |
| 20 | Polls, interactive and business messages, view-once, location, contact cards | PRD §9.9, F-CNV-11/13/15/16, F-CMP-13; DESIGN CreatePoll, SendLocation | 03 | 11, 12 | TR-062 | spec |
| 21 | Contacts and new chat: contact list, new chat, new contact, contact info | PRD §9.19 F-CON-*; DESIGN NewChat, NewContact, ContactInfo, ChatsFab (the new-chat button and Join via invite link, from item 17) | 05 | 9 | TR-063 | spec |
| 23 | Privacy and security: app lock, locked chats and folder, FLAG_SECURE, privacy settings, blocked, disappearing messages | PRD §9.15 F-SEC-*; TRD §7.8; DESIGN AppLock, LockedChats, Privacy, Disappearing | 09 | 16, 17 | TR-066 | spec |
| 24 | Updates tab: followed channels, read-only feed, mute, empty state (F-UPD-4, from item 31) | PRD §9.12 F-UPD-*, §11.5; DESIGN Updates, Channel | 07 | 9 | TR-067 | plan |
| 22 | Groups: create, info, admin actions, permissions, invite links and join, leave, @mentions | PRD §9.10 F-GRP-*, F-CMP-5; DESIGN GroupInfo, GroupPerms, NewGroupMembers, NewGroupDetails, InvitePreview | 05 | 21 | TR-065 | plan |
| 25 | Voice calls: Telecom, call state machine, call audio, incoming call on the lock screen, in-call screen, call log, proximity, missed calls | PRD F-CAL-1–5/7/8/10; TRD §7.10; DESIGN Calls, VoiceCall, IncomingCall | 06 | 5, 16 | TR-068 | spec |
| 26 | Video calls: CameraX capture, GL renderer, draggable preview, PiP, thermal limits | PRD F-CAL-6; TRD §7.10; DESIGN VideoCall | 06 | 25 | TR-076 | spec |
| 27 | Chat export: text or ZIP, progress and cancel, save or share, allow-export setting | PRD §9.16 F-EXP-*; TRD §7.9; DESIGN ExportChat | 05 | 21 | — | not started |
| 26 | Video calls: CameraX capture, GL renderer, draggable preview, PiP, thermal limits | PRD F-CAL-6; TRD §7.10; DESIGN VideoCall | 06 | 25 | — | not started |
| 27 | Chat export: text or ZIP, progress and cancel, save or share, allow-export setting | PRD §9.16 F-EXP-*; TRD §7.9; DESIGN ExportChat | 05 | 21 | TR-071 | spec accepted |
| 28 | Settings screens: profile, appearance, notifications, storage and data, linked device with unlink and relink, proxy, diagnostics, About | PRD §9.17 F-SET-*, F-ONB-8, §11.7; DESIGN Settings to About, Unlinked | 09, 01 | 16, 23 | [TR-072](triage.md) | spec |
<<<<<<< HEAD
| 29 | Empty, loading, error and offline states; accessibility audit; motion polish | PRD §10.5, §10.8, §10.9; DESIGN ChatsEmpty | all | 17–28 | TR-073 | plan |
| 30 | Hardening: Baseline Profile, Macrobenchmarks, 7-day soak, APK size check, v1.1.0 (owner, 2026-12-07) | PRD §12, §13 M8, §14; TRD §13 | 10 | all | TR-074 | spec |
| 31 | P2 items: group calls (F-CAL-9), Quick Settings tile (F-SYS-6); the Updates empty state (F-UPD-4) moved to item 24 (owner, 2026-12-23) | PRD §9.13, §9.18 | 06, 08 | 26, 5 | TR-075 | intent |
=======
| 29 | Empty, loading, error and offline states; accessibility audit; motion polish | PRD §10.5, §10.8, §10.9; DESIGN ChatsEmpty | all | 17–28 | TR-073 | spec accepted |
| 30 | Hardening: Baseline Profile, Macrobenchmarks, 7-day soak, APK size check, v1.1.0 (owner, 2026-12-07) | PRD §12, §13 M8, §14; TRD §13 | 10 | all | TR-074 | plan |
| 31 | P2 items: group calls (F-CAL-9), Quick Settings tile (F-SYS-6); the Updates empty state (F-UPD-4) moved to item 24 (owner, 2026-12-23) | PRD §9.13, §9.18 | 06, 08 | 26, 5 | TR-075 | spec accepted (owner, 2026-12-24, PR 119) |
>>>>>>> origin/main

## Changes (`changes/`)

_One line per change folder, newest first: number, title, triage IDs, path, status. Added when the folder is
created._

<<<<<<< HEAD
- [042-video-calls](changes/042-video-calls/intent.md): 1:1 video calls: placing and answering them, the video call screen with the corner preview and switch camera, switching between voice and video, picture-in-picture, and steps down for heat, build-order item 26. TR-076. Full. Intent accepted (owner, 2026-12-24, PR 108; yes to all ten, one fork change: the camera seam); spec next. Documents only; built after item 25 and the UI overhaul (steps 3a and 3b), in the owner's own Claude Code session.
- [046-hardening](changes/046-hardening/intent.md): hardening before v1.1.0: Macrobenchmarks and a Baseline Profile, memory and battery measured, the APK size check, a 7-day soak, a bug bash and the v1.1.0 release prepared for the owner, build-order item 30. TR-074. Full. Intent accepted (owner, 2026-12-24, PR 106; yes to all twelve); spec next. Documents only; built after the UI overhaul, in the owner's own session.
- [047-group-calls-and-tile](changes/047-group-calls-and-tile/intent.md): group calls, marked experimental (ringing and joining, starting one in a group, call links, group video tiles, calling a group back, a switch to turn them off), and the Quick Settings tile with the connection's state, build-order item 31. TR-075. Full. Intent accepted (owner, 2026-12-24, PR 113; yes to all eleven, one fork change: group calls on in the Android build, set by the app); spec next. Documents only; built after items 25, 26 and 30, in the owner's own Claude Code session.
- [045-states-accessibility-motion](changes/045-states-accessibility-motion/spec.md): empty, loading, error and offline states on every list screen, the offline banner, the crash-loop guard and the fatal page, the accessibility audit and the motion review, build-order item 29. TR-073. Full. Intent accepted (owner, 2026-12-24, PR 107; yes to all twelve, no fork change); spec accepted (owner, 2026-12-24, PR 115, EGM done; one small bridge change, a panic hook); plan part 1 in review (PR 123). Documents only; built after the UI overhaul and items 17 to 28, in the owner's own session.
- [044-settings](changes/044-settings/intent.md): the Settings tab and its screens: profile, chats and appearance, notifications, storage and data, linked device with keep or wipe on unlink and the "Device unlinked" screen, network proxy, diagnostics and About, build-order item 28. TR-072. Full. Intent accepted (owner, 2026-12-24, PR 110; yes to all fourteen: a fork change so a logout keeps the archive and asks keep or wipe; latency and previews for received links left out); spec next. Documents only; built after the UI overhaul (steps 3b and 3c) and items 16 and 23, in the owner's own session.
- [043-chat-export](changes/043-chat-export/intent.md): exporting a chat as text or a ZIP with its downloaded attachments, with progress and cancel, then Save to… or Share, build-order item 27. TR-071. Full. Intent accepted (owner, 2026-12-24, PR 109; yes to all eleven: one fork change to start an export on Android, count it first and write the phone's time zone; exports stop while the app lock is locked); spec next. Documents only; built after the UI overhaul, in the owner's own session.
=======
- [042-video-calls](changes/042-video-calls/spec.md): 1:1 video calls: placing and answering them, the video call screen with the corner preview and switch camera, switching between voice and video, picture-in-picture, and steps down for heat, build-order item 26. TR-076. Full. Intent accepted (owner, 2026-12-24, PR 108; yes to all ten, one fork change: the camera seam); spec written, the owner's four answers recorded, EGM review done and its fixes applied (the call window: a TRD change, owner's yes); spec accepted (owner, 2026-12-24, PR 120); plan part 1 next. Documents only; built after item 25 and the UI overhaul (steps 3a and 3b), in the owner's own Claude Code session.
- [046-hardening](changes/046-hardening/spec.md): hardening before v1.1.0: Macrobenchmarks and a Baseline Profile, memory and battery measured, the APK size check, a 7-day soak, a bug bash and the v1.1.0 release prepared for the owner, build-order item 30. TR-074. Full. Intent accepted (owner, 2026-12-24, PR 106; yes to all twelve); spec accepted (owner, 2026-12-24, PR 116); plan part 1 next. Documents only; built after the UI overhaul, in the owner's own session.
- [047-group-calls-and-tile](changes/047-group-calls-and-tile/spec.md): group calls, marked experimental (ringing and joining, starting one in a group, call links, group video tiles, calling a group back, a switch to turn them off), and the Quick Settings tile with the connection's state, build-order item 31. TR-075. Full. Intent accepted (owner, 2026-12-24, PR 113; yes to all eleven, one fork change: group calls on in the Android build, set by the app); spec accepted (owner, 2026-12-24, PR 119; thirteen answers, EGM review done, fork change is the switch only); plan part 1 next. Documents only; built after items 25, 26 and 30, in the owner's own Claude Code session.
- [045-states-accessibility-motion](changes/045-states-accessibility-motion/spec.md): empty, loading, error and offline states on every list screen, the offline banner, the crash-loop guard and the fatal page, the accessibility audit and the motion review, build-order item 29. TR-073. Full. Intent accepted (owner, 2026-12-24, PR 107; yes to all twelve, no fork change); spec accepted (owner, 2026-12-24, PR 115, EGM done; one small bridge change, a panic hook); plan part 1 next. Documents only; built after the UI overhaul and items 17 to 28, in the owner's own session.
- [044-settings](changes/044-settings/spec.md): the Settings tab and its screens: profile, chats and appearance, notifications, storage and data, linked device with keep or wipe on unlink and the "Device unlinked" screen, network proxy, diagnostics and About, build-order item 28. TR-072. Full. Intent accepted (owner, 2026-12-24, PR 110; yes to all fourteen: a fork change so a logout keeps the archive and asks keep or wipe; latency and previews for received links left out); [spec](changes/044-settings/spec.md) accepted (owner, 2026-12-24, PR 117; yes to all five, EGM fixes accepted, screen lock before View chats). Plan part 1 next.
- [043-chat-export](changes/043-chat-export/spec.md): exporting a chat as text or a ZIP with its downloaded attachments, with progress and cancel, then Save to… or Share, build-order item 27. TR-071. Full. Intent accepted (owner, 2026-12-24, PR 109; yes to all eleven: one fork change to start an export on Android, count it first and write the phone's time zone; exports stop while the app lock is locked). Spec draft: a linked device is told about Advanced chat privacy, so such chats are greyed out; yes to all three questions; EGM review run, every fix applied, one export at a time with the newest start winning (owner, 2026-12-24). Spec accepted (owner, 2026-12-24, PR 118). Documents only; built after the UI overhaul, in the owner's own session.
>>>>>>> origin/main
- [041-get-code-after-changed-number](changes/041-get-code-after-changed-number/build.md): "Get code" works again after the number was changed during a request. TR-069. Light. Merged (PR 103).
- [039-updates-and-channels](changes/039-updates-and-channels/spec.md): the Updates tab with followed channels, search and filters, and the read-only channel feed with mute, build-order item 24. TR-067. Full. Intent accepted (owner, 2026-12-23, PR 93; yes to all twelve: one fork change for older posts, counts, the badge and the link; F-UPD-4 moved here from item 31). Spec accepted (owner, 2026-12-24, PR 96; yes to all eight answers, including three from the EGM review: the core keeps which channels are followed, view counts shown when WhatsApp sends them, desktop's channel mute fixed too). Plan part 1 agreed (owner, 2026-12-24, PR 111; yes to all six answers; EGM review run, 3 blockers fixed; desktop's Channels filter also lists followed channels with no post) ([plan](changes/039-updates-and-channels/plan.md)); part 2 (screens) written after the UI overhaul. Documents only; built after the UI overhaul (steps 3a and 3b), in the owner's own session.
- [040-voice-calls](changes/040-voice-calls/intent.md): voice calls, with the Calls tab and call log, placing calls, ringing on the lock screen, the in-call screen, Telecom and audio routes, proximity, calls answered elsewhere, missed calls and which app rings, build-order item 25. TR-068. Full. Intent accepted (owner, 2026-12-22, PR 94; yes to all ten); spec accepted (owner, 2026-12-24, PR 98; [spec](changes/040-voice-calls/spec.md): EGM done; owner said yes to all thirteen questions; two fork pull requests, the audio seam and the phone-only path for calls ZapFast does not ring; video calls ring on the phone only until item 26); [plan](changes/040-voice-calls/plan.md) part 1 agreed (owner, 2026-12-24, PR 112; data and core, no screens). Documents only; built after the UI overhaul (steps 3a and 3b), in the owner's own session.
- [038-privacy-and-security](changes/038-privacy-and-security/intent.md): app lock, locked chats and the Locked chats folder, `FLAG_SECURE`, Privacy settings, Blocked contacts and disappearing messages, build-order item 23. TR-066. Full. Intent accepted (owner, 2026-12-22, PR 95; yes to all twelve, one fork change for the default message timer); [spec](changes/038-privacy-and-security/spec.md) accepted (owner, 2026-12-24, PR 97; yes to all answers and the EGM review's fixes); [plan](changes/038-privacy-and-security/plan.md) part 1 agreed (owner, 2026-12-24, PR 122; EGM review applied). Documents only; built after the UI overhaul (steps 3a and 3b), in the owner's own session.
- [037-groups](changes/037-groups/spec.md): New group, Group info, editing a group, admin actions, permissions and the invite link, exit and exit and delete, and @mentions in the composer, build-order item 22. TR-065. Full. Intent accepted (owner, 2026-12-22, PR 92; yes to all thirteen); spec accepted (owner, 2026-12-24, PR 99; yes to all seven, EGM review run); plan part 1 agreed (owner, 2026-12-24, PR 121; EGM review run, both choices accepted). Documents only; built after the UI overhaul (steps 3a and 3b) and item 21, in the owner's own session.
- [036-contacts-and-new-chat](changes/036-contacts-and-new-chat/intent.md): the new-chat button and its menu, New chat with the contact list, New contact, contact info, and Media, links and docs, build-order item 21. TR-063. Full. Intent accepted (owner, 2026-12-22, PR 79; yes to all ten, one fork change for a contact's About); spec drafted, owner answered three questions; [spec](changes/036-contacts-and-new-chat/spec.md) accepted (owner, 2026-12-22, PR 80; seven answers, EGM done); [plan](changes/036-contacts-and-new-chat/plan.md) part 1 drafted (one fork pull request: About and the save result), EGM review done and its fixes applied; plan part 1 agreed (owner, 2026-12-22, PR 89); part 2 after steps 3a and 3b. Documents only; built after the UI overhaul (steps 3a and 3b), in the owner's own session.
- [035-polls-and-rich-messages](changes/035-polls-and-rich-messages/intent.md): poll bubbles, voting and creating polls, location bubbles and sending a location, contact cards and sending one, interactive and business messages, and view-once on a linked device, build-order item 20. TR-062. Full. Intent accepted (owner, 2026-12-22, PR 77), with the owner's nine answers: a fork change to send contact cards; ZapFast's own Material 3 Expressive map card, not OpenStreetMap tiles; [spec](changes/035-polls-and-rich-messages/spec.md) drafted (PR 82), owner's yes to its four questions and to the EGM review's two fork questions (the core checks contact numbers and reads received cards); EGM fixes made; spec merged (PR 82); [plan](changes/035-polls-and-rich-messages/plan.md) part 1 drafted (bridge, data and the fork change; no screens), owner's yes to its five questions; EGM review done, owner's yes to its two fork edits (refusals in blocked and read-only chats, retry on tap), fixes made; plan part 1 agreed (owner, 2026-12-22, PR 86); part 2 after the overhaul. Documents only; built after the UI overhaul (step 3a), in the owner's own session.
- [034-emoji-stickers-gifs](changes/034-emoji-stickers-gifs/intent.md): the expression panel with emoji, stickers and GIFs, stickers in the conversation, favorites, packs and the sticker maker, keyboard GIFs and stickers, the quick bar's "+", round videos and motion photos, build-order item 19. TR-061. Full. Intent accepted (owner, 2026-12-22, PR 78; yes to all eleven questions); [spec](changes/034-emoji-stickers-gifs/spec.md) accepted (owner, 2026-12-22, PR 81); [plan](changes/034-emoji-stickers-gifs/plan.md) part 1 agreed (owner, 2026-12-22, PR 87); part 2 after step 3a. Documents only; built after overhaul step 3a, in the owner's own session.
- [033-search-and-starred](changes/033-search-and-starred/spec.md): search from the chat list and inside a chat, and the starred messages lists, build-order item 18. TR-060. Full. Intent and spec accepted (owner, 2026-12-22, PRs 64 and 65); [plan](changes/033-search-and-starred/plan.md) part 1 agreed (owner, 2026-12-22, PR 71); part 2 (the screens) after overhaul steps 3a and 3b. Documents only; built after the UI overhaul, in the owner's own session.
- [032-chat-list-actions](changes/032-chat-list-actions/intent.md): selecting, swiping, pinning, muting, archiving, favorites, labels, filters, the Archived screen, and clear and delete on the chat list, build-order item 17. TR-059. Full. Intent accepted (owner, 2026-12-22, PR 62); [spec](changes/032-chat-list-actions/spec.md) drafted, the owner's four answers in; EGM review done and its fixes applied (owner, 2026-12-22: no fork change, the new-chat button moves to item 21); spec accepted (owner, 2026-12-22, PR 66); [plan](changes/032-chat-list-actions/plan.md) part 1 drafted; EGM review done and its fixes applied; plan part 1 agreed (owner, 2026-12-22, PR 72); part 2 after step 3b. Item 11 is no longer needed first (owner, 2026-12-22). Documents only; built after the UI overhaul (step 3b).
- [031-message-notifications](changes/031-message-notifications/intent.md): message notifications with Reply and Mark as read, withdrawal on read, a tap opening the chat, channels, conversation shortcuts, the launcher dot and which app announces (F-NOT-11), build-order item 16. TR-058. Full. Intent accepted (owner, 2026-12-22, PR 63); [spec](changes/031-message-notifications/spec.md) accepted (owner, 2026-12-22, PR 67); [plan](changes/031-message-notifications/plan.md) part 1 agreed (owner, 2026-12-22, PR 76). Documents only; built after the overhaul and item 15.
- [024-scheme-and-contrast](changes/024-scheme-and-contrast/intent.md): vibrant colours from the phone's accent and the contrast outline, step 2b of change 020. TR-051. Full. Intent accepted; [spec](changes/024-scheme-and-contrast/spec.md) accepted; [plan](changes/024-scheme-and-contrast/plan.md) agreed; merged (PR 61); [build.md](changes/024-scheme-and-contrast/build.md).
- [030-share-and-links](changes/030-share-and-links/spec.md): sharing into ZapFast from other apps, `wa.me` and invite links, and launcher shortcuts, build-order item 15. TR-057. Full. Intent and spec accepted (PRs 52 and 57); [plan](changes/030-share-and-links/plan.md) part 1 agreed (owner, 2026-12-22, PR 60); part 2 (the screens) after the overhaul steps and item 13's part 2. Documents only; built after the overhaul and item 13.
- [029-voice-notes](changes/029-voice-notes/plan.md): voice notes, recording and playback with the waveform, speed, autoplay, the earpiece and the mini player, and received audio files, build-order item 14. TR-056. Full. Intent and spec accepted; plan part 1 agreed.
- [028-media-send](changes/028-media-send/spec.md): sending photos, videos and documents, with the send preview, upload progress, pasted images, and save and share, build-order item 13. TR-055. Full. Intent and spec accepted; [plan](changes/028-media-send/plan.md) part 1 agreed, part 2 after step 3a; built after the UI overhaul.
- [027-expressive-onboarding](changes/027-expressive-onboarding/intent.md): the first-run and linking screens brought up to DESIGN v1.1, step 3c of change 020, its last (button presses, screen moves, a haptic when the first sync completes, the QR tab at the largest font). TR-054. Full. Intent accepted (owner, 2026-12-23); [spec](changes/027-expressive-onboarding/spec.md) accepted. [Plan](changes/027-expressive-onboarding/plan.md) agreed (PR 105); building.
- [026-expressive-chat-list](changes/026-expressive-chat-list/intent.md): the chat list and tabs brought up to DESIGN v1.1, step 3b of change 020 (heavier unread names, a row press, fade between tabs, rows that glide). TR-053. Full. Intent accepted; [spec](changes/026-expressive-chat-list/spec.md) accepted; [plan](changes/026-expressive-chat-list/plan.md) agreed (PR 91). Merged (PR 100); [build.md](changes/026-expressive-chat-list/build.md).
- [025-expressive-conversation](changes/025-expressive-conversation/intent.md): the conversation brought up to DESIGN v1.1, step 3a of change 020 (messages slide in, reactions pop, press shapes, the move into a chat). TR-052. Full. Intent accepted; [spec](changes/025-expressive-conversation/spec.md) accepted; [plan](changes/025-expressive-conversation/plan.md) agreed. Merged (PR 83); [build.md](changes/025-expressive-conversation/build.md).
- [023-expressive-foundation](changes/023-expressive-foundation/intent.md): the Material 3 Expressive foundation, step 2a of change 020 (speed tokens, haptics in components, M3E buttons and groups, the collapsing title, transitions, a recording host on sample data). TR-050. Full. Intent accepted; [spec](changes/023-expressive-foundation/spec.md) accepted; [plan](changes/023-expressive-foundation/plan.md) agreed; merged (PR 47); [build.md](changes/023-expressive-foundation/build.md).
- [021-conversation-name-and-pills](changes/021-conversation-name-and-pills/build.md): the conversation top bar's name drawn in `onSurface`, and date pills that no longer overlap. TR-046. Light. Merged (PR 37).
- [020-expressive-overhaul](changes/020-expressive-overhaul/spec.md): the UI brought up to Material 3 Expressive: DESIGN.md revision, design-system foundation, then each built screen area; gap table in [review.md](changes/020-expressive-overhaul/review.md). TR-045. Full. Step 1 merged: spec (PR 40), DESIGN.md v1.1 and PRD §10.2, §10.5 (PR 41). Step 2a merged (TR-050, change 023, PR 47). 2b (TR-051, change 024, PR 61), 3a (TR-052, change 025, PR 83) and 3b (TR-053, change 026, PR 100) merged. Next, the last one: 3c (TR-054, 027).
- [018-composer](changes/018-composer/intent.md): the composer and sending text, build-order item 10. TR-042. Full. Merged (PR 35).
- [015-chat-list](changes/015-chat-list/intent.md): the owner's chats, read-only, in the main shell, build-order item 7. TR-038. Full. Merged (PR 28; spec revision 3: online while on screen).
- [016-conversation](changes/016-conversation/intent.md): reading a conversation, build-order item 9. TR-039. Full. Merged (PR 33).
- [019-media-receive](changes/019-media-receive/intent.md): photos, videos, GIFs and documents in a conversation, the viewer and the player, build-order item 12. TR-043. Full. Merged (PR 38).
- [009-dev-resources](changes/009-dev-resources/build.md): leaner disk and memory use, device tests on the OnePlus. TR-032. Light. Merged (PR 14).
- [017-ci-docs-skip](changes/017-ci-docs-skip/build.md): CI skips the core and the Android checks on a pull request that changes only documents. TR-041. Light. Merged (PR 30).
- [014-ci-pr-core-cache](changes/014-ci-pr-core-cache/build.md): CI keeps the built core when another job of the workflow changes. TR-037. Light. Merged (PR 25).
- [013-faster-cycle](changes/013-faster-cycle/build.md): faster cycle without fewer checks: batched questions, standing merge go-ahead, the next item's documents ahead, a module-first local loop. TR-036. Light. Merged (PR 24).
- [010-ci-speed](changes/010-ci-speed/build.md): CI reuses the core when nothing it is built from changed. TR-033. Light. Merged (PR 19).
- [011-ci-rust-cache-key](changes/011-ci-rust-cache-key/build.md): CI's build cache keys only on the pinned Rust. TR-034. Light. Merged (PR 21).
- [012-ci-offline-wait](changes/012-ci-offline-wait/build.md): CI's emulator waits until Android reports no network. TR-035. Light. Merged (PR 23).
- [008-release-pipeline](changes/008-release-pipeline/intent.md): releases the phones can install and update, build-order item 8. TR-031. Full. Merged (PR 16); [build.md](changes/008-release-pipeline/build.md).
- [007-onboarding](changes/007-onboarding/intent.md): first run, linking and the initial sync, build-order item 6. TR-030. Full. Merged (PR 18); [build.md](changes/007-onboarding/build.md).
- [006-connection-service](changes/006-connection-service/intent.md): the connection stays alive in the background, build-order item 5. TR-028. Full. Merged (PR 12); [build.md](changes/006-connection-service/build.md).
- [005-design-system](changes/005-design-system/intent.md): the design-system foundation, build-order item 4. TR-027. Full. Merged (PR 10); [build.md](changes/005-design-system/build.md).
- [004-ffi-bridge](changes/004-ffi-bridge/plan.md): the app starts the core and shows its link status, build-order item 3. TR-025. Full. Merged (PR 7); [build.md](changes/004-ffi-bridge/build.md).
- [003-core-fork](changes/003-core-fork/build.md): core fork `android-core`, build-order item 2. TR-024. Full. Merged (PR 5).
- [002-drift-check-1](changes/002-drift-check-1/build.md): corrections from the first drift check. TR-023. Light. Merged (PR 4).
- [001-scaffold](changes/001-scaffold/build.md): repository scaffold. TR-002. Light. Merged (PR 2).

## System review (`system-review/`)

| # | Module | Status |
|---|---|---|
| 01 | [Onboarding and linking](system-review/01-onboarding-and-linking.md) | Not built; purpose and plan only |
| 02 | [Chat list and organization](system-review/02-chat-list-and-organization.md) | Not built; purpose and plan only |
| 03 | [Conversation and messaging](system-review/03-conversation-and-messaging.md) | Not built; purpose and plan only |
| 04 | [Media, voice and expressions](system-review/04-media-voice-and-expressions.md) | Not built; purpose and plan only |
| 05 | [Chat info, groups and contacts](system-review/05-chat-info-groups-and-contacts.md) | Not built; purpose and plan only |
| 06 | [Calls](system-review/06-calls.md) | Not built; purpose and plan only |
| 07 | [Updates (channels)](system-review/07-updates.md) | Not built; purpose and plan only |
| 08 | [Notifications and system integration](system-review/08-notifications-and-system.md) | Not built; purpose and plan only |
| 09 | [Settings, privacy and security](system-review/09-settings-privacy-and-security.md) | Not built; purpose and plan only |
| 10 | [Platform](system-review/10-platform.md) | Not built; purpose and plan only |

## Questions

_Every open question, grouped by topic, each pointing at the document that holds the details. When answered:
write the answer into that document and remove the line here._

The 18 setup questions (TR-003 to TR-020) were answered on 2026-11-29 and written into the PRD, TRD and DESIGN.md.


## Later work (agreed, not scheduled)

_Each gets a triage line when it is picked up._

IDs are `LW-nnn`, not the guide's `T-nnn`, which would clash with the TRD's `T-01`… (owner, 2026-11-29).

| ID | What | Why |
|---|---|---|
| ~~LW-001~~ | ~~Install the toolchain on this machine: WSL2 Ubuntu 24.04, Rust 1.98.0 with Android targets, `cargo-ndk`, a Linux NDK, JDK 21, SDK Platform 37, an x86_64 emulator image~~ | Done 2026-11-29 (TR-021): see the [system map](system-map.md#this-machine) |
| LW-002 | Protect `main` on `Mrunal-Shah7/whatsapp-expressive` (pull requests only) | The remote exists and `main` is pushed (2026-11-29); the cycle assumes nothing reaches `main` without a pull request |
| LW-004 | Generate the release keystore, store it offline, add the CI secrets | The owner's steps: [releasing.md](releasing.md) (change 008); needed before `v0.1.0` |
| LW-005 | A rollback story for releases | Android blocks downgrades without an uninstall, and an uninstall loses the archive ([system map](system-map.md#how-it-deploys)) |
| LW-006 | The smoke checklist `system-review/checklists/00-smoke.md` and its first run | Left for the first change with screens (build-order item 6 or 7) |

## Drift checks

_One row per check of the system reviews against the code (drift-check skill), newest first. The reports
themselves are in `drift/`, which git ignores._

| Date | Modules | Divergences | Triage |
|---|---|---|---|
| 2026-11-30 | 01–10 | 4, all in the reviews (09, 10); 01–08 none; corrected | TR-023 |

## Runs (`runs/`)

_One line per run, newest first: date, checklist, build, result in a sentence, triage IDs it opened._

- [2026-12-23, 026](runs/2026-12-23-026-expressive-chat-list.md): step 3b on the OnePlus: smoothness, recordings, the real app.
- [2026-12-22, 025](runs/2026-12-22-025-expressive-conversation.md): the conversation's motions, scrolling before and after, two test messages in "You".
- 2026-12-22, change 024 ([log](runs/2026-12-22-024-scheme-and-contrast.md)), debug `feature/vivid-contrast`: colours, contrast and accent changed with a chat open; a scrolling loss found and fixed. None opened.
- 2026-12-22, change 023 ([log](runs/2026-12-22-023-expressive-foundation.md)), debug `feature/expressive-foundation`: the title measured (the smooth one ships), the real app walked, the haptics counted, 12 motions recorded. None opened.
- 2026-12-22, [04 media](system-review/checklists/04-media-voice-and-expressions.md) ([log](runs/2026-12-22-019-media-receive.md)), debug `feature/media-receive`: MED-01, 04 and 05 passed, 05 after a fix on the branch; the rest not repeated. None opened.
- 2026-12-21, [04 media](system-review/checklists/04-media-voice-and-expressions.md) ([log](runs/2026-12-21-019-media-receive.md)), debug `feature/media-receive`: MED-02 to 06 passed after fixes on the branch; MED-01 and 07 to 09 not checked. None opened.
