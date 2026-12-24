# ZapFast for Android — Product Requirements Document (PRD)

| Field | Value |
|---|---|
| Product | ZapFast for Android |
| Application ID | `com.xenostar.zapfast` |
| Document | PRD v1.0 |
| Companion document | `TRD.md` (Technical Requirements Document) |
| Owner | XENOSTAR (Mrunal Shah) |
| Status | Locked for implementation |
| Date | 2026-11-29 |

> This PRD, the TRD and `docs/design/DESIGN.md` (with its reference screens in `docs/design/screens/`) are the single source of truth for ZapFast for Android. If code, issues, or chat history disagree with these documents, the documents win until they are deliberately amended (see §17, Change control). The PRD owns **what** and **why**. DESIGN.md and its screens own **how it looks**: every size, colour value, shape and type token. The TRD owns **how it is built**. Where this PRD gives a visual value, DESIGN.md wins.

---

## Table of contents

1. Summary
2. Background
3. Goals and non-goals
4. User and usage context
5. Product principles
6. Locked decisions (decision log)
7. Scope overview
8. Information architecture and navigation
9. Functional requirements
10. Design requirements (Material 3 Expressive)
11. Screen specifications
12. Non-functional requirements
13. Milestones and release plan
14. v1.0 acceptance criteria
15. Risks and mitigations
16. Future and out of scope
17. Change control
18. Glossary

---

## 1. Summary

ZapFast for Android is a personal, unofficial WhatsApp client for Android phones. It links to an existing WhatsApp account as a **companion (linked) device**, the same way WhatsApp Web or Desktop does.

The protocol, encryption, local archive, media handling and calling engine come from the open-source **ZapFast** desktop client (`crmne/zapfast`, MIT, Rust). They run as a native Rust library. The entire user interface is new and native: Kotlin with Jetpack Compose, built fully on **Material 3 Expressive (M3E)**. The bar for visual quality is a Pixel-style M3E app: big expressive type, shape morphing, springy motion, dynamic color and floating components.

The app is built for one user (the owner) and is distributed only to the owner's own devices through signed GitHub Releases and Obtainium.

## 2. Background

- WhatsApp's official Android app can only be primary on one phone. Its own companion mode for a second phone exists, but the owner wants ZapFast's lighter, privacy-respecting, open implementation and a fully M3E interface.
- ZapFast desktop proved that a Rust client (`whatsapp-rust`) can provide near-complete messaging, media, and 1:1 calls without a browser engine, with an encrypted local archive.
- ZapFast's core (backend worker, archive, model, calls) is almost entirely separate from its egui UI. It talks to the UI almost only through a `Command` (UI → core) / `Event` (core → UI) channel (TRD §4.1 lists the few desktop couplings the patch set removes). That makes a native Android UI over the same core practical.

## 3. Goals and non-goals

### 3.1 Goals

| ID | Goal |
|---|---|
| G-1 | Offer every capability the ZapFast core supports, on an Android phone, in one release line (v1.0). |
| G-2 | Be a showcase M3E app: as expressive as the reference Pixel music player (§10.1). |
| G-3 | Deliver messages within NFR-6's 2 s while the app is in the background, through an always-on foreground service. |
| G-4 | Feel instant: chat list visible in under 1 second from a cold start on the owner's phone, and 120 Hz-smooth scrolling. |
| G-5 | Keep all data on the device, encrypted at rest. No ZapFast servers, no telemetry, no analytics. |
| G-6 | Make it easy to maintain: track upstream ZapFast fixes with low effort. |

### 3.2 Non-goals

- Publishing to the Play Store or distributing to other people.
- Contributing the Android app upstream to `crmne/zapfast`.
- Tablet or foldable layouts (phones only; see D-03).
- Multiple WhatsApp accounts (deferred; see §16).
- Implementing WhatsApp protocol features that the ZapFast core does not support. They wait for upstream (see §7.3).
- Automation of any kind (bots, scheduled or bulk sending, APIs). WhatsApp bans automated accounts, and this inherits ZapFast's product boundary.
- Translations other than English in v1.

## 4. User and usage context

### 4.1 User

There is exactly one user: the owner, a technical user (B.Tech, Android power user who runs custom ROMs). They are comfortable sideloading, granting special permissions and reading logs.

### 4.2 Device topology (per D-07)

| Primary WhatsApp | ZapFast runs on | Also on that phone | Linking method |
|---|---|---|---|
| Phone 1 (official app) | Phone 2 | The official WhatsApp app, itself linked as a companion | QR scan (Phone 1 scans Phone 2's screen) **or** pairing code |

ZapFast on the primary phone itself is not a target. Because the official companion app shares Phone 2, both would notify and ring for the same account; F-NOT-11 decides which app owns notifications and calls. The pairing-code flow stays the default tab (F-ONB-4).

### 4.3 Companion constraints (WhatsApp rules, not ours)

- The primary phone must stay registered. Linked devices are logged out if the primary is inactive for an extended period (about 14 days).
- WhatsApp limits the number of linked devices per account (currently 4). On Phone 2, the official companion app and ZapFast use two of them.
- Unofficial clients may violate WhatsApp's Terms of Service, and accounts can be suspended. The owner accepts this risk (R-1).

### 4.4 Key usage scenarios

1. Read and reply to chats throughout the day; notifications arrive within NFR-6's 2 s, with inline reply.
2. Send photos, documents and voice notes; play received videos and voice notes.
3. Take and place 1:1 voice and video calls, with the system call UI, Bluetooth headset and earpiece.
4. Keep private chats locked behind biometrics; lock the whole app.
5. Export a chat's history to share or keep.
6. Browse followed channels in the Updates tab.

## 5. Product principles

1. **Core parity first, expressiveness always.** Every core feature gets a well-designed M3E surface. No "desktop port" screens.
2. **Local and private by default.** Nothing leaves the device except traffic to WhatsApp's servers, link previews (for links you send and links you receive), and GIF search and trending GIFs. Location previews are drawn on the device (change 035). All of it honours the proxy set in F-SET-8. Message contents are never logged at release log levels.
3. **Fewer settings, good defaults** (inherited from ZapFast). A new setting needs a written justification in the PRD.
4. **Reliability beats features.** No lost messages, no stuck sends, no silent disconnects. Connection state is always visible.
5. **Android-native behavior.** Predictive back, edge-to-edge, system share sheet, MessagingStyle notifications, Telecom-integrated calls and the system photo picker. Don't reinvent what Android does well.
6. **No automation, ever** (inherited from ZapFast).

## 6. Locked decisions (decision log)

| ID | Decision | Choice | Rationale |
|---|---|---|---|
| D-01 | Purpose | Personal use only; no upstream contribution | Owner's intent |
| D-02 | Name and ID | Name **ZapFast**, application ID **`com.xenostar.zapfast`** | Owner's choice; the ID is permanent once installed |
| D-03 | Form factor | **Phones only**; portrait-first, landscape supported for media viewer and video calls | Owner's choice |
| D-04 | Min / target SDK | **minSdk 31 (Android 12)**, compile/target the latest stable SDK (see TRD) | Native dynamic color, modern FGS and notification rules |
| D-05 | Architecture | **Rust core (ZapFast) + Kotlin/Jetpack Compose UI**, bridged with UniFFI | Native IME, accessibility and M3E; reuses the proven core. Rejected: porting the desktop egui UI (no native IME, accessibility or M3E) |
| D-06 | Repo setup | Repo `Mrunal-Shah7/whatsapp-expressive`, **public** (owner, 2026-12-06); the core comes from the owner's fork `Mrunal-Shah7/zapfast` (branch `android-core`) as a git submodule | A small core patch set is needed (see TRD §4); the fork keeps upstream sync simple |
| D-07 | Device topology | ZapFast runs on a second phone that also has the official app linked as a companion (§4.2); pairing code is the default link path, QR the alternative | Owner's setup (2026-11-29). Both apps on one phone need a single notification and call owner (F-NOT-11) |
| D-08 | Feature scope (v1) | **Everything the ZapFast core supports**, single account | Owner: "all features … or what ZapFast could offer" |
| D-09 | Extra v1 features | Voice and video calls, app lock and locked chats, chat export | Owner selected |
| D-10 | Accounts | **Single account** in v1 | Multi-account not selected |
| D-11 | Navigation | Floating nav bar: **Chats · Updates · Calls · Settings** | Owner's choice |
| D-12 | Background | **Always-on foreground service** | Companions get no push; instant delivery and ringing calls. Rejected: periodic polling (WorkManager), which delays messages and calls by minutes |
| D-13 | Distribution | **GitHub Releases + Obtainium**, signed APK built by CI on tag | Owner's choice |
| D-14 | Languages | **English only**; all strings in resources | Owner's choice |
| D-15 | ABIs | **arm64-v8a only** for release APKs (x86_64 test builds for CI emulators only; see TRD) | Owner's choice; covers both phones |
| D-16 | Color | **The phone's accent colour only** (no per-chat tinting, no color picker), in a vibrant scheme the app builds itself (§10.2; DESIGN.md §3.2), plus AMOLED black option; the same scheme from ZapFast green `#00A884` only where the ROM lacks dynamic color | Owner's choice (reworded 2026-12-22, change 024) |
| D-17 | Typeface | **Roboto Flex** (variable, bundled) | Owner's choice |
| D-18 | Shapes | **Expressive shapes + morphing**: circles in lists, MaterialShapes in hero spots, morph on press and selection | Owner's choice |
| D-19 | Theme mode | Follow system light/dark, plus optional **pure-black (AMOLED)** dark mode | Owner's choice |
| D-20 | Chat list | **Flat list** (classic rows, no cards) inside an M3E screen frame | Owner's choice |
| D-21 | Chat background | **Subtle doodle pattern**, tinted from the color scheme | Owner's choice |
| D-22 | Composer | **Floating pill composer + morphing mic↔send button** | Owner's choice |
| D-23 | Motion | **Full expressive** (expressive MotionScheme, spring physics, haptics), honoring the system's remove-animations setting | Owner's choice |
| D-24 | Dev machine | **Windows**; Rust builds in **WSL2** (see TRD §9) | Owner's machine; vendored OpenSSL/SQLCipher cross-compiles reliably only from a Unix host |
| D-25 | App architecture | **MVVM + Hilt + Kotlin Flows**, single activity (exceptions: `ShareActivity` for the share sheet and `IncomingCallActivity` for ringing on the lock screen), Navigation 3 | Owner's choice |
| D-26 | Quality bar | **Thorough**: Rust tests, unit tests, screenshot tests, instrumented UI tests on an emulator in CI | Owner's choice |
| D-27 | Telemetry | None. Crash and diagnostic logs stay local and are exported manually | Principle 2 |

## 7. Scope overview

### 7.1 In scope for v1.0

Everything in §9 marked **P0** or **P1**. P2 items may slip to v1.x without blocking v1.0.

"Everything the core supports" (G-1, D-08) means the requirements in §9, against upstream ZapFast v0.21.3 (TRD header). A core capability with no §9 row is out of scope until it gets one (§17).

### 7.2 Priority definitions

- **P0:** required for daily-driver use; blocks v1.1.0 (pre-releases, §13, may ship without it).
- **P1:** required for v1.0 (core parity).
- **P2:** nice to have; ships when ready.

### 7.3 Blocked on the upstream core (not v1, tracked)

These are current ZapFast-core limits. They become candidates when `whatsapp-rust`/ZapFast adds support:

- Posting and viewing **Status**
- **Communities**
- **Publishing** to channels
- Creating **call links**
- **Screen sharing**
- Payments, shopping and interactive forms
- In-app playback of some exotic media formats. Android's Media3 covers most of these anyway; see F-MED-6.

## 8. Information architecture and navigation

```
App
├── Onboarding (first run / unlinked)
│   ├── Welcome
│   ├── Permissions (notifications, battery exemption)
│   └── Link device (pairing code ⇄ QR)
├── App lock gate (when enabled)
└── Main (floating nav bar)
    ├── Chats
    │   ├── Search (chats + messages)
    │   ├── Filters: All · Unread · Favorites · Groups · [labels…]
    │   ├── Archived / Locked (folders)
    │   ├── FAB menu: New chat · New group · New contact · Join via link
    │   └── Conversation
    │       ├── Chat info (contact / group)
    │       │   ├── Media, links & docs
    │       │   ├── Starred in chat
    │       │   ├── Disappearing messages
    │       │   ├── Group admin (members, permissions, invite link)
    │       │   └── Export chat
    │       ├── Media viewer
    │       ├── Message info (receipts)
    │       └── Pinned messages
    ├── Updates
    │   └── Channel (read-only feed)
    ├── Calls
    │   ├── Call log
    │   └── In-call screen (also reachable from notification / PiP)
    └── Settings
        ├── Profile
        ├── Privacy (+ Blocked)
        ├── Chats & appearance
        ├── Notifications
        ├── Storage & data
        ├── App lock
        ├── Linked device
        ├── Network (proxy)
        ├── Starred messages
        ├── Labels
        ├── Diagnostics
        └── About
```

Navigation rules:

- The bottom nav bar is visible only on the four top-level destinations. It hides on downward scroll and reappears on upward scroll.
- Back is predictive everywhere. From a non-Chats tab, back returns to Chats; from Chats, back leaves the app.
- Notifications, links and shortcuts deep-link straight into a Conversation, with Chats underneath it on the back stack. Sharing into ZapFast from another app sends from a sheet over that app and leaves the owner there (change 030).

## 9. Functional requirements

Each requirement has an ID (`F-<AREA>-n`) and a priority. "Core" means the ZapFast core already implements the capability; the work is UI and Android integration.

### 9.1 Onboarding and linking (ONB)

| ID | Pri | Requirement |
|---|---|---|
| F-ONB-1 | P0 | The welcome screen explains in two lines that ZapFast is an unofficial companion client and that the account is at risk. Continuing requires an explicit acknowledgment, which is stored. |
| F-ONB-2 | P0 | Request the `POST_NOTIFICATIONS` permission with a rationale screen. |
| F-ONB-3 | P0 | Request a battery-optimization exemption with a rationale; explain that without it messages may be delayed. If denied, show a persistent warning chip in Settings. |
| F-ONB-4 | P0 | **Pairing-code link** (default tab): the user enters their phone number with a country picker (default +91). The app shows the 8-character code in large expressive type with a copy button, plus step-by-step instructions (WhatsApp → Linked devices → Link a device → Link with phone number instead). |
| F-ONB-5 | P0 | **QR link** (second tab): show the QR full-width, refresh it automatically as the core rotates it, and hold screen brightness while it's visible. |
| F-ONB-6 | P0 | Show live link status (Starting, Waiting, Connecting, Connected, Failed with reason) with an M3E LoadingIndicator, and morph to a success shape on Connected. |
| F-ONB-7 | P0 | After linking, show the initial sync progress (count or percent) and let the user enter the app while the sync continues in the background. |
| F-ONB-8 | P1 | When the account is logged out remotely, show a full-screen "Device unlinked" state with **Relink**, and keep or wipe the local archive at the user's choice. |

### 9.2 Chat list (CHL)

| ID | Pri | Requirement |
|---|---|---|
| F-CHL-1 | P0 | Flat list of chats sorted by last activity; pinned chats on top (up to WhatsApp's limit; the core enforces it). |
| F-CHL-2 | P0 | Each row shows the avatar (circle), name, last-message preview with a sender prefix in groups, time, unread badge, and icons for mute, pin, receipt status, disappearing messages and voice or media type. Typing and recording presence replaces the preview live. |
| F-CHL-3 | P0 | Filters as an M3E connected ButtonGroup/ToggleButton row: All · Unread · Favorites · Groups, then the user's labels. |
| F-CHL-4 | P0 | Search: an M3E SearchBar that expands to full screen and finds chats, contacts and message hits (core `SearchMessages`), with highlighted matches. Tapping a message hit opens the chat at that message. |
| F-CHL-5 | P0 | Long-press selects rows and shows a HorizontalFloatingToolbar with Pin, Mute, Archive, Mark read/unread, Lock and Delete; Favorite and Labels are in the top bar's overflow menu. |
| F-CHL-6 | P1 | Swipe actions: swipe right to archive, swipe left to mark read/unread, with spring-back and haptic feedback at the threshold. |
| F-CHL-7 | P0 | "Archived" and "Locked" entry rows appear at the top when non-empty. Locked opens only after authentication (F-SEC-3). |
| F-CHL-8 | P0 | Expressive FAB menu (FloatingActionButtonMenu): New chat, New group, New contact, Join via invite link. |
| F-CHL-9 | P0 | Show connection state in the top app bar's subtitle ("Connecting…", "Waiting for network", "Syncing 34%") with a ContainedLoadingIndicator. Hide it when connected. |
| F-CHL-10 | P1 | Drafts appear as "Draft: …" in the preview (core `SaveDraft`). |
| F-CHL-11 | P1 | Mute options: 8 hours, 1 week, Always. Muting syncs to the phone (core). |
| F-CHL-12 | P1 | Expanded search has scope chips: All, Photos, Links, Docs. |
| F-CHL-13 | P1 | The camera button in the Chats top bar takes a photo, then opens the chat picker to send it. |
| F-CHL-14 | P1 | Pulling down on the chat list asks the core to reconnect (`Reconnect`) and shows an M3E LoadingIndicator while syncing. |

### 9.3 Conversation: reading (CNV)

| ID | Pri | Requirement |
|---|---|---|
| F-CNV-1 | P0 | Message bubbles: outgoing and incoming with distinct tonal colors, grouping of consecutive messages (shape changes by position in the group), timestamps, edited marker, and receipt ticks (sent, delivered, read, played). |
| F-CNV-2 | P0 | Render formatted text: \*bold\*, \_italic\_, \~strike\~, \`\`\`mono\`\`\`, inline \`code\`, bulleted and numbered lists, quotes, and mentions (tappable). Text direction is correct for RTL scripts and BiDi text. Links are tappable, and phone numbers and emails are detected. |
| F-CNV-3 | P0 | Quoted replies render inside the bubble; tapping one scrolls to the original and highlights it with a brief shape pulse. |
| F-CNV-4 | P0 | Reactions render as a pill under the bubble; tapping it shows who reacted. |
| F-CNV-5 | P0 | Link previews show the title, description and thumbnail (core `FetchLinkPreview`). |
| F-CNV-6 | P0 | Infinite history: scrolling up loads archived pages, then requests older history from the phone (core `FetchOlder`). The phone-unavailable state is shown inline. |
| F-CNV-7 | P0 | Date separators float as sticky pills; there's an unread divider and a "jump to bottom" FAB with the unread count. |
| F-CNV-8 | P0 | System messages (group changes, disappearing timer changes, security code changes, missed calls) render as centered tonal chips. |
| F-CNV-9 | P0 | The top app bar shows the avatar, name, and presence ("online", "typing…", "last seen…"; core `Presence`). Tapping it opens Chat info. Actions: video call, voice call, overflow. |
| F-CNV-10 | P0 | Pinned-messages banner under the app bar; it cycles through pins and tapping jumps to each one. |
| F-CNV-11 | P1 | Interactive/business messages: buttons, lists, quick replies and copy-code buttons, as the core supports. Unsupported kinds show an "Open on your phone" chip. |
| F-CNV-12 | P0 | Read receipts are sent when the chat is visible: the app is unlocked, in the foreground and showing that chat (core `MarkRead`), respecting the privacy setting. The same rule decides when a chat's notifications are suppressed. |
| F-CNV-13 | P1 | View-once media: WhatsApp delivers it only to the primary phone, never to a linked device, so ZapFast shows a labelled bubble with "Open on your phone" (change 035). |
| F-CNV-14 | P1 | Deleted ("This message was deleted") and edited messages update in place, with an animation. |
| F-CNV-15 | P1 | Location messages show the sender's map picture, or ZapFast's own drawn map card when there is none, and tapping opens the system maps app via a `geo:` intent. |
| F-CNV-16 | P1 | Contact cards (vCard) show the name and number, with Message and Add contact actions. |

### 9.4 Composer and sending (CMP)

| ID | Pri | Requirement |
|---|---|---|
| F-CMP-1 | P0 | A floating pill composer above the keyboard (imePadding) with emoji/sticker toggle, a multiline text field (max 6 visible lines, then scrolling), an attach button and a camera button. |
| F-CMP-2 | P0 | The primary button **morphs**: a mic (cookie shape) when the input is empty, a send button (rounded square) when text is present. Spring animation and a haptic tick. |
| F-CMP-3 | P0 | Reply mode: swipe right on a bubble (with a haptic at the threshold) or choose Reply; a quoted preview card attaches above the composer and can be dismissed. |
| F-CMP-4 | P0 | Edit mode: edit your own text message within WhatsApp's edit window (core `EditText`). |
| F-CMP-5 | P0 | @mentions in groups: an autocomplete popup filtered by member names. |
| F-CMP-6 | P0 | Link preview generated while typing (core `FetchLinkPreview`) and shown as a dismissible card. |
| F-CMP-7 | P0 | Attach sheet (an M3E bottom sheet with expressive shape buttons): Gallery (system Photo Picker), Camera, Document (Storage Access Framework), Location, Contact, Poll, Sticker. |
| F-CMP-8 | P0 | Media send preview: a carousel of the selected items with captions per item, an "HD"/document toggle, and a view-once toggle for single photos (core `SendFiles` with `documents` and `view_once`). |
| F-CMP-9 | P0 | Typing and recording presence is sent while composing (core `Composing`). |
| F-CMP-10 | P0 | Drafts persist per chat (core `SaveDraft`) and are restored on reopen. |
| F-CMP-11 | P0 | Outgoing messages show pending (clock), sent, failed (retry action) and upload progress (WavyCircularProgressIndicator on the media). |
| F-CMP-12 | P1 | Paste an image from the clipboard; the keyboard's image/GIF insertion (rich content receiver) attaches the media. |
| F-CMP-13 | P1 | Send location: current location via the platform location service, with a preview on ZapFast's drawn map card and confirmation (core `SendLocation`). Precise location permission is requested only at that moment; if it is refused, nothing is sent (change 035). |

### 9.5 Message actions (ACT)

Message actions come from a long-press. Long-press enters selection mode, and a HorizontalFloatingToolbar shows the actions for the selection. A quick reaction bar floats above the pressed bubble.

| ID | Pri | Requirement |
|---|---|---|
| F-ACT-1 | P0 | React with the quick bar (6 defaults plus a "+" that opens the full emoji picker; the "+" comes with build-order item 19). |
| F-ACT-2 | P0 | Reply, Copy (part of a text is copied from the "Select text" sheet), Forward (multi-chat picker, honoring the forward limit), Star, Pin (duration options), Delete for me, Delete for everyone (within the window), Edit, Info (receipts per member, core `WatchReceipts`). |
| F-ACT-3 | P0 | Multi-select across messages: copy combined text with sender and time, matching ZapFast desktop's format: one line per message, in chat order (not selection order), joined by newlines: `[H:MM, M/D/YYYY] Name: text`, 24-hour time without a leading zero on the hour, the date month first, unpadded (`[9:05, 8/18/2026] Ada: hello`). The name is as F-CON-1 gives it; our own messages carry our profile name, or `You` without one. Before the text, where they apply: a reply as `(replying to Name: "…")` (its first 48 characters, then `…`) and a marker such as `[photo]`, `[video]`, `[GIF]`, `[voice message, 0:12]`, `[audio]`, `[document: name.pdf]`, `[sticker]`, `[location]`, `[contact: Name]`, `[poll: question]`; after it, reactions as ` (❤️ Name, 👍 Name)`. Mentions read as `@Name`; formatting marks are dropped (upstream `src/ui/conversation.rs` `selected_text`, `src/util.rs` `copy_stamp`; read for change 004). |
| F-ACT-4 | P1 | "Save to device" for media (MediaStore, Pictures/ZapFast, Movies/ZapFast or Downloads/ZapFast) and Share via the system share sheet. Both are in the selection's overflow menu. |
| F-ACT-5 | P1 | Report/block from an unknown-number chat banner. |

### 9.6 Media: photos, videos, documents (MED)

| ID | Pri | Requirement |
|---|---|---|
| F-MED-1 | P0 | Images render inline with an aspect-correct expressive shape (rounded, merging with the bubble), a blurred thumbnail placeholder, and tap-to-download when not auto-downloaded. |
| F-MED-2 | P0 | Auto-download policy per network type (Wi-Fi / mobile) for photos, audio, videos and documents. Attachments over 64 MiB never auto-download (core rule). |
| F-MED-3 | P0 | Full-screen media viewer: swipe between the chat's media, pinch-zoom, double-tap zoom, swipe-down to dismiss with a shared-element transition back to the bubble, and actions for Reply, Forward, Share, Save, Star and Delete. |
| F-MED-4 | P0 | Videos play inline (no autoplay; tap to play) and full-screen, with a scrubber and Picture-in-Picture. |
| F-MED-5 | P0 | Documents show a type icon, name, size and page count where known; tapping opens them with a system app via `FileProvider`. |
| F-MED-6 | P0 | Playback uses Android's media stack, so formats beyond desktop ZapFast's H.264-only limit play in-app when the device can decode them. |
| F-MED-7 | P0 | GIFs (MP4 GIFs) autoplay muted and loop while visible. |
| F-MED-8 | P1 | Round video messages (video notes) play inside a circle shape, inline. |
| F-MED-9 | P1 | Chat info → "Media, links & docs" grid/list (core `LoadChatMedia`). |
| F-MED-10 | P1 | Motion photos: play the embedded clip on long-press (core `DownloadMotion`). |
| F-MED-11 | P1 | Download progress is shown on the media (wavy indicator), with cancel and retry. |
| F-MED-12 | P1 | The video player has a speed chip, skip back and forward 10 s, mute and rotate. |

### 9.7 Voice messages (VOI)

| ID | Pri | Requirement |
|---|---|---|
| F-VOI-1 | P0 | Hold the mic to record; slide left to cancel; slide up to lock hands-free. Show a live waveform and timer. Haptic on start, lock and cancel. |
| F-VOI-2 | P0 | Locked recording offers pause, resume, preview playback and send. |
| F-VOI-3 | P0 | Playback bubble: play/pause button (morphing shape), a **waveform scrubber** (core-provided waveform), elapsed/total time, and a speed toggle (1×, 1.5×, 2×) persisted per chat (core `SetChatVoiceSpeed`). |
| F-VOI-4 | P0 | Consecutive unplayed voice notes autoplay in sequence. Mark them played (core `MarkPlayed`). |
| F-VOI-5 | P0 | The proximity sensor switches to the earpiece and turns the screen off while the phone is at the ear. |
| F-VOI-6 | P1 | Background playback continues when leaving the chat, with a dismissible mini player card above the floating nav bar (§10.1). |
| F-VOI-7 | P1 | Pause other apps' media while recording or playing (audio focus). |

### 9.8 Emoji, stickers and GIFs (STK)

| ID | Pri | Requirement |
|---|---|---|
| F-STK-1 | P0 | A unified expression panel replaces the keyboard, with tabs for Emoji, GIFs and Stickers, a search field, and skin-tone variants for emoji. |
| F-STK-2 | P0 | Stickers: recent, favorites, installed packs; animated WebP and supported Lottie stickers animate; tap to send (core `SendSticker`). |
| F-STK-3 | P1 | Sticker pack management: view, import from URL/archive (core `ImportStickerUrl`, `AddStickerPack`), delete, reorder; preview a pack from a received sticker (core `ViewStickerPack`). |
| F-STK-4 | P1 | Sticker maker: create a sticker from an image (core `MakeSticker`, picture edit), including from the share sheet. |
| F-STK-5 | P0 | GIF search and trending (core `SearchGifs`); tap to send (core `SendGif`). |
| F-STK-6 | P1 | Save a received sticker to favorites (core `SaveSticker`). |

### 9.9 Polls (POL)

| ID | Pri | Requirement |
|---|---|---|
| F-POL-1 | P0 | Create poll: question, 2–12 options with drag-to-reorder, single/multiple answer toggle (core `CreatePoll`). |
| F-POL-2 | P0 | Poll bubble: options with animated result bars, voter avatars, vote/unvote (core `VotePoll`), "View votes" sheet. |

### 9.10 Groups (GRP)

| ID | Pri | Requirement |
|---|---|---|
| F-GRP-1 | P0 | New group: pick members (searchable contact list with chips), then set the name, picture and disappearing timer (core `CreateGroup`). |
| F-GRP-2 | P0 | Group info: name, description, picture (edit if allowed), member list with admin badges, and the participant count. |
| F-GRP-3 | P1 | Admin actions: add or remove members, make or dismiss admins, edit the permissions toggles, and reset or share the invite link (core `ChangeGroupMember`, `SetGroupPermission`, `GroupInviteLink`). |
| F-GRP-4 | P0 | Leave group; Exit and delete. |
| F-GRP-5 | P0 | Join via invite link: preview the group (core `PreviewInvite`), then join (core `JoinInvite`). Handle `chat.whatsapp.com` links opened from other apps (intent filter). |

### 9.11 Organization: search, starred, pinned, labels, archive (ORG)

| ID | Pri | Requirement |
|---|---|---|
| F-ORG-1 | P0 | Global search as in F-CHL-4; in-chat search with up/down navigation through hits (core `SearchChatMessages`). |
| F-ORG-2 | P0 | Starred messages: a global list and a per-chat list; tapping jumps to the message. |
| F-ORG-3 | P0 | Labels: create, rename, recolor, delete; assign to chats; filter by label (core label commands). |
| F-ORG-4 | P0 | Archive and unarchive; the "Keep chats archived" behavior follows the core setting. |
| F-ORG-5 | P0 | Favorites: mark chats as favorites; Favorites filter. |
| F-ORG-6 | P1 | Clear chat, Delete chat (with confirmation). |

### 9.12 Updates tab (UPD)

| ID | Pri | Requirement |
|---|---|---|
| F-UPD-1 | P1 | List followed channels with avatar, name, last update preview, time and mute state. |
| F-UPD-2 | P1 | Channel feed: read-only conversation-style feed, media, link previews and reaction counts where available; mute/unmute (core channel mutes). |
| F-UPD-4 | P2 | Empty state explains that channel following is managed from the phone. |
| F-UPD-5 | P1 | Updates has a search and filters: All, Unread, Muted. |

### 9.13 Calls (CAL)

| ID | Pri | Requirement |
|---|---|---|
| F-CAL-1 | P0 | Calls tab: call log (core `LoadCallLog`) with direction, type, missed state, time and duration. Tap the row icon to call back; long-press to delete. |
| F-CAL-2 | P0 | Place 1:1 **voice** and **video** calls from the conversation, the call log or contact info (core `StartCall`). |
| F-CAL-3 | P0 | Incoming calls ring with a full-screen incoming UI on the lock screen and a CallStyle notification with Answer and Decline (core `AnswerCall`, `DeclineCall`). |
| F-CAL-4 | P0 | Calls are integrated with Android Telecom (self-managed): audio routing (earpiece, speaker, Bluetooth, wired), interaction with cellular calls (hold/decline), and the system's ongoing-call chip. |
| F-CAL-5 | P0 | In-call screen (M3E): large avatar in a morphing MaterialShape that pulses with the remote audio level, the name, a timer and the call state. A ButtonGroup of controls: mute, speaker/route picker, video toggle, flip camera, end (a large red pill). |
| F-CAL-6 | P0 | Video calls: full-screen remote video, a draggable local preview (rounded square, snaps to corners), camera switch, and Picture-in-Picture on home/back. |
| F-CAL-7 | P0 | The proximity sensor turns the screen off for voice calls at the ear. |
| F-CAL-8 | P1 | Calls answered elsewhere (on the phone) are reflected correctly (core `PhoneOnlyCall`). |
| F-CAL-9 | P2 | Group calls: join and receive, marked "experimental", matching the core's status. |
| F-CAL-10 | P1 | Missed-call notification with Call back and Message actions. |
| F-CAL-11 | P1 | Decline an incoming call with a quick-reply message (preset chips, or edit one) **[VERIFY@M0: core support]**. |
| F-CAL-12 | P1 | The Calls item in the nav bar shows a badge with the number of unseen missed calls. |
| F-CAL-13 | P1 | The Calls tab has All and Missed filters and a "New call" FAB that opens the contact picker. |

### 9.14 Notifications and background (NOT)

| ID | Pri | Requirement |
|---|---|---|
| F-NOT-1 | P0 | An always-on foreground service keeps the connection alive. Its persistent notification is minimal (low importance, silent, its own channel) and shows the connection state. |
| F-NOT-2 | P0 | The service starts on boot and after an app update, and restarts if killed. A network change triggers an immediate reconnect. |
| F-NOT-3 | P0 | Message notifications use MessagingStyle: per-chat conversation notifications with the sender name and avatar, group conversation titles, inline **Reply** (RemoteInput), **Mark as read**, and a grouped summary. |
| F-NOT-4 | P0 | Respect per-chat mute and the global/do-not-disturb settings. Muting also mutes on the phone (core). |
| F-NOT-5 | P0 | Notifications are withdrawn when a chat is read here **or on the phone** (core read-sync events). |
| F-NOT-6 | P0 | Tapping a notification opens the conversation scrolled to the announced message. |
| F-NOT-7 | P1 | Conversation shortcuts are published for recent chats, so Android's "Conversations" priority, per-conversation notification settings, and Direct Share work. |
| F-NOT-8 | P1 | Notification channels: Messages, Groups, Calls (incoming), Missed calls, Connection (service), Downloads/Uploads, Errors. Per-chat custom sounds use per-conversation channels. |
| F-NOT-9 | P0 | Locked chats never show content in notifications ("New message"). With app lock on, content is hidden on the lock screen. |
| F-NOT-10 | P1 | The app-icon badge shows unread chats through the launcher's notification dots. |
| F-NOT-11 | P1 | If the official WhatsApp app is installed on the same phone, onboarding asks once which app owns message notifications and which owns calls; ZapFast stays silent for what it doesn't own. The choice can be changed in Settings › Notifications. |

### 9.15 Privacy and security (SEC)

| ID | Pri | Requirement |
|---|---|---|
| F-SEC-1 | P0 | The archive database is encrypted at rest (SQLCipher), its key protected by Android Keystore. Decrypted media and exports rely on the app sandbox and file-based encryption. No cloud backup (backup disabled). A rooted device is out of scope; app lock and locked chats are privacy gates in the UI, not separate encryption. |
| F-SEC-2 | P0 | **App lock**: optional. Unlock with biometric or device credential. Timeout options: immediately, 1 min, 5 min, 30 min. Screen content is hidden in Recents while locked. |
| F-SEC-3 | P0 | **Locked chats**: lock or unlock a chat (core `SetLocked`); locked chats move to the Locked folder, which opens only after biometric or device-credential auth. Content is hidden in notifications, search and share targets. Locked chats are never published as launcher, Direct Share or conversation shortcuts; existing ones are removed when a chat is locked. |
| F-SEC-4 | P0 | Privacy settings mirror the account: last seen, online, profile photo, about, groups, read receipts (core `AccountPrivacy`). |
| F-SEC-5 | P0 | Blocked contacts: list, block, unblock (core block commands). |
| F-SEC-6 | P0 | Disappearing messages: per-chat timer (Off, 24 h, 7 d, 90 d) and display of the timer state (core `SetDisappearingTimer`). |
| F-SEC-7 | P0 | `FLAG_SECURE` on the lock screen, the locked-chats folder and locked conversations. View-once media is not viewed on ZapFast (F-CNV-13, change 035). |
| F-SEC-8 | P0 | Logs never contain message contents, phone numbers, keys or QR/pairing payloads at release log levels. |
| F-SEC-9 | P1 | If the archive key is lost (for example after a ROM reflash), an "Archive key lost" screen explains it and offers to relink and start a fresh archive (core `StartOverArchive`). |

### 9.16 Chat export (EXP)

| ID | Pri | Requirement |
|---|---|---|
| F-EXP-1 | P1 | Export a chat's locally saved history as **text** or a **ZIP with downloaded attachments** (core `ExportChat`), with a progress indicator (wavy linear) and cancel. |
| F-EXP-2 | P1 | Save the output via the Storage Access Framework (user picks the location), or share it via the share sheet. |
| F-EXP-3 | P1 | Honor the chat's "allow export" setting (core `SetChatExportAllowed`). |

### 9.17 Settings (SET)

| ID | Pri | Section | Contents |
|---|---|---|---|
| F-SET-1 | P0 | Profile | Photo (crop/edit), name, about; own phone number (read-only) |
| F-SET-2 | P0 | Privacy | F-SEC-4 items, Blocked contacts, Disappearing default |
| F-SET-3 | P0 | Chats & appearance | Theme: System / Light / Dark; **AMOLED black** toggle; doodle background on/off; font size follows the system; Enter-to-send toggle (off by default) |
| F-SET-4 | P0 | Notifications | Global on/off per category (opens the system channel settings), message preview on/off, Battery-exemption status |
| F-SET-5 | P0 | Storage & data | Storage usage breakdown (core `StorageStats`), clear media cache, auto-download policy (F-MED-2), history prefetch toggle (core `SetHistoryPrefetch`) |
| F-SET-6 | P0 | App lock | Enable, timeout |
| F-SET-7 | P0 | Linked device | Link status, device name, **Unlink** (with keep/wipe local data), **Relink** |
| F-SET-8 | P1 | Network | Proxy (SOCKS5/HTTP; core `SetProxy`) |
| F-SET-9 | P0 | Starred, Labels | Entry points |
| F-SET-10 | P1 | Diagnostics | Export redacted logs (zip via the share sheet), connection details, core version and commit |
| F-SET-11 | P0 | About | App version, core (zapfast) commit, licenses (open-source notices), the unofficial-client disclaimer |
| F-SET-12 | P1 | Linked device | Shows the connection latency, for example "Connected · 38 ms" **[VERIFY@M0: core support]** |
| F-SET-13 | P1 | Chats & appearance | "Keep chats archived" switch (the core setting of F-ORG-4) and a "Text size" row that opens the system font settings |

### 9.18 Android system integration (SYS)

| ID | Pri | Requirement |
|---|---|---|
| F-SYS-1 | P0 | Edge-to-edge on every screen; predictive back animations (system and in-app). |
| F-SYS-2 | P0 | **Share target**: receive text, links, images, videos and files from other apps, pick chats (multi-select), optionally add a caption, then send. Direct Share targets show recent chats. |
| F-SYS-3 | P1 | Handle `https://wa.me/<number>`, `whatsapp://send?phone=`, and `chat.whatsapp.com/<code>` links (user picks ZapFast in the chooser). |
| F-SYS-4 | P1 | Launcher shortcuts for the top 4 chats (dynamic shortcuts). |
| F-SYS-5 | P1 | Per-app language is not needed (English only); system font scale up to 200% is supported without clipping. |
| F-SYS-6 | P2 | Quick Settings tile: "ZapFast connection" status that opens the app. |

### 9.19 Contacts (CON)

| ID | Pri | Requirement |
|---|---|---|
| F-CON-1 | P0 | The contact list comes from WhatsApp (core contacts/address-book names), with address-book names taking priority as on desktop. A person's name, in this order: the name saved in the phone's address book; else their WhatsApp profile name with a `~` before it (`~Ada`); else the chat's own name, unless it is only digits; else their number, formatted; else `Unknown`. Our own account reads `You` (upstream `src/app.rs` `person_name_of`; read for change 004). Reading the device contacts is **not required** in v1. |
| F-CON-2 | P0 | New contact: enter a number with its country code and a name; the core checks whether it's on WhatsApp (core `NewContact`, `SaveContact`). |
| F-CON-3 | P0 | Contact info: photo (opens a full view in a cookie shape), about, phone, shared media, groups in common, block, mute, disappearing, export, lock. |
| F-CON-4 | P1 | Contact pickers (New chat, New group, New call) have an A–Z fast scroller. |

## 10. Design requirements (Material 3 Expressive)

### 10.1 Reference and quality bar

The reference is the owner's Pixel-style M3E music player (four screenshots supplied 2026-11-29: Home "Your Mix", Now Playing, Library, Lyrics). These are the traits ZapFast must carry over:

| Reference trait | Where it appears | ZapFast application |
|---|---|---|
| Huge, wide display type for screen titles ("Your Mix", "Library") | Home, Library | Top-level screen titles use **display/headline emphasized** styles in Roboto Flex with a widened width axis, collapsing into the top app bar on scroll (LargeFlexibleTopAppBar behavior). |
| Floating, rounded, detached bottom nav bar with a pill indicator | All | Floating nav bar for Chats/Updates/Calls/Settings, inset from the screen edges with large corner radius. |
| Floating mini-player card above the nav bar | Home, Library | Floating "ongoing" cards above the nav bar: **active call** chip and **voice-note mini player** (F-VOI-6). |
| MaterialShapes artwork (circles, pill/capsule, morphing) | Home | Hero avatars (profile, contact info, in-call) use MaterialShapes and morph; Onboarding illustrations use shape compositions. |
| Big tonal round icon buttons (settings gear, top-right actions) | Home, Library | Top-bar actions use filled-tonal icon buttons at 48–56 dp with full/round shapes. |
| Connected ButtonGroup with shape-shifting selected item | Now Playing (prev / pause / next), bottom toggles | Call controls; media viewer controls; voice-note recording controls. |
| Wavy progress / seek bar | Now Playing, Lyrics | Voice-note scrubber, media download/upload progress, export progress. |
| Segmented toggle pills (Synced / Static; SONGS / ALBUMS) | Library, Lyrics | Chat filters row; Link tabs (Pairing code / QR); Updates/Calls sub-filters. |
| Large rounded-square primary action that morphs (pause button) | Lyrics, Now Playing | Composer mic↔send morph; call answer button. |
| Large corner radii on containers (28–48 dp) | Everywhere | Sheets, dialogs, composer pill, media cards, the conversation's top surface. |

**Acceptance bar:** the reference screenshots set the intent. The test is DESIGN.md §13: each screen's Roborazzi images in dark and light match `docs/design/screens/`.

### 10.2 Color

- A vibrant colour scheme the app builds from the phone's system accent colour, at the phone's contrast level (DESIGN.md §3.2). **No per-chat re-tinting** (D-16).
- Where dynamic colour is not available: the same vibrant style from seed `#00A884`.
- **AMOLED black** (D-19): a switch, separate from the theme choice. When on and the theme is dark (including System at night), `background`/`surface`/`surfaceContainerLowest` are pure `#000000` and the other surface containers are darkened (values: DESIGN.md §3).
- Bubbles: outgoing uses `primaryContainer`/`onPrimaryContainer`, incoming uses `surfaceContainerHigh`/`onSurface`. Quote stripes use `primary` for self and a deterministic per-sender accent in groups. Sender names use a stable palette derived from the scheme's tertiary/secondary families, kept to WCAG AA contrast.
- State colors: errors use `error`/`errorContainer`; the end-call button uses `error`; the answer button uses `primary` (green appears only through the fallback scheme).

### 10.3 Typography

- **Roboto Flex** variable font, bundled (D-17), with the full M3 type scale **plus the M3E emphasized styles**.
- Expressive usage:
  - Top-level screen titles ("Chats", "Updates", "Calls", "Settings"): large, emphasized, with a widened width axis and higher weight. They collapse into the title on scroll.
  - Pairing code: large, tabular figures, letter-spaced, in groups of 4.
  - In-call name: headlineLarge emphasized. The timer uses tabular figures.
  - Sizes, weights and axes for every style, including message text and metadata: DESIGN.md §4.
- System font scale up to 200% must not clip or overlap; bubbles reflow.

### 10.4 Shape

- Use the M3E shape scale (extra-small through extra-extra-large/full) and **MaterialShapes** (cookie, clover, sunny, pill, soft burst and others) for decorative and hero elements (D-18).
- **Circles** for list avatars (chat list, members, call log).
- **Hero avatars** (contact or group info header, own profile, in-call, incoming call): a MaterialShape chosen deterministically per chat (hash of the chat ID across the six shapes in DESIGN.md §5.3). It **morphs** to a circle on press, and in calls it breathes with the audio level.
- **Bubbles:** large rounded corners; within a consecutive group, the corners facing the neighbouring bubble shrink (values per position: DESIGN.md §5.2).
- **Buttons:** shape morph on press (round → squircle) per M3E; selected toggle buttons change shape.
- **Composer pill:** full-rounded (28 dp). **Mic button:** cookie (4-sided) shape; **Send:** rounded square. The transition between them is a morph.

### 10.5 Motion and haptics

- `MotionScheme.expressive()` globally (D-23). Spatial springs for position and size, effects springs for color and alpha.
- Required motion moments:
  - Shared-element transitions: chat row avatar → conversation app-bar avatar; media bubble → viewer.
  - Mic↔send morph; play↔pause morph; nav-bar indicator stretch; FAB menu expansion.
  - New message arrival: bubble springs in from the bottom; reaction pill pops.
  - Swipe-to-reply: the bubble follows the finger with resistance, and a reply icon scales in.
  - Pull-down sync: an M3E LoadingIndicator (shape-morphing) for "syncing".
- Haptics (`HapticFeedbackConstants`): the moments listed in DESIGN.md §7.
- Respect the system "Remove animations" setting: springs collapse to fades or instant changes; shape morphs are disabled.

### 10.6 Iconography

- **Material Symbols Rounded**, with a filled variant for selected or active states (nav bar, toggles).
- Icon buttons have a 48 dp minimum touch target.

### 10.7 Chat background (doodle)

- An original, tileable doodle pattern built from Material Symbols outlines (chat bubble, camera, music note, phone, heart, star, coffee, paper plane and so on). It is **not** WhatsApp's pattern.
- Tinted with `onSurface` at a low alpha (DESIGN.md §3.4) over `surfaceContainerLowest`, or over black in AMOLED mode.
- It scrolls with the content (parallax 0.5×) and can be turned off in Settings (F-SET-3).

### 10.8 Accessibility

- TalkBack: every bubble announces sender, content summary, time and status. Custom actions (Reply, React, Forward, Delete) are available in the TalkBack actions menu.
- Contrast: WCAG AA for text; the doodle never reduces bubble-text contrast.
- Touch targets ≥ 48 dp; no gesture-only actions (every swipe action has a menu alternative).
- Font scaling up to 200%; reduced motion is honored.

### 10.9 Empty, loading, error and offline states

Each list screen has designed states: an empty-state illustration (a MaterialShape composition and one line of text), a loading skeleton shimmer (respecting reduced motion), inline error with retry, and an offline banner that slides in under the top app bar.

## 11. Screen specifications

### 11.1 Onboarding

- **Welcome:** large MaterialShape cluster (cookie, pill, circle) in primary/tertiary containers, title "ZapFast" in display emphasized, and a two-line disclaimer card. A large filled "Get started" button.
- **Permissions:** one card per permission, with an expressive icon in a shape, a rationale and a Grant button. Granted cards collapse with a check-morph.
- **Link:** a connected two-segment toggle, "Pairing code" | "QR code". Pairing: number field → code shown huge → steps list. QR: full-width QR in a rounded container, with a refresh LoadingIndicator ring.

### 11.2 Chats

- A large emphasized title "Chats" collapses into the app bar. Right side: a tonal camera button (quick photo send) and an overflow menu.
- A SearchBar under the title, then the filter toggle row, then a flat list with circular avatars (sizes: DESIGN.md §6).
- FAB menu at the bottom end, above the floating nav bar.
- Connection subtitle and loading indicator (F-CHL-9).

### 11.3 Conversation

- Top app bar: back, avatar (shared element), name, presence, call actions, overflow. The surface is `surfaceContainer` with a large bottom radius when scrolled (a "floating header" look).
- Body: the doodle background, bubbles, sticky date pills, and a pinned banner.
- Bottom: the floating pill composer and morphing action button; the reply/edit card docks above the pill; the expression panel replaces the IME with matched height.
- Selection mode: the top app bar turns into a selection count, and a HorizontalFloatingToolbar appears near the bottom.

### 11.4 Chat info (contact or group)

- A big hero shape avatar (MaterialShape) centered, with the name in headline emphasized and the number or member count underneath.
- An action ButtonGroup row: Message/Voice call/Video call/Search (contact) or Add/Voice call/Video call/Search (group).
- Sections as segmented expressive lists (allowed here even though the chat list is flat): Media preview strip, Notifications, Disappearing, Lock chat, Export, Starred, Members (group), Danger zone (Block / Leave / Delete) in error colors.

### 11.5 Updates

- Large title "Updates", then a "Channels" list with avatars, last update and an unread dot. The channel feed reuses the conversation renderer in read-only mode.

### 11.6 Calls

- Large title "Calls", filter toggles (All | Missed), then the list. FAB: "New call" (contact picker).
- **In-call screen:** see F-CAL-5/F-CAL-6. The background is a large SoftBurst shape that rotates slowly behind the avatar (DESIGN.md, VoiceCall). The control ButtonGroup sits at the bottom inside a large rounded container, like the reference Now Playing controls.
- **Incoming call:** the hero shape avatar breathes. Answer is a large primary rounded-square and Decline a large error pill. Swipe-up-to-answer is not needed (two big buttons).

### 11.7 Settings

- Large title "Settings". At the top, a profile card in a big rounded container with a shape avatar, name and about.
- Then segmented expressive list groups, each row with a tonal icon in a circle (as in Pixel settings).

### 11.8 Media viewer

- Edge-to-edge black, with gesture zoom. The top and bottom bars auto-hide. A bottom floating toolbar holds Reply/Forward/Share/Save/Star/Delete. A caption sheet expands on tap.

### 11.9 Lock screen (app lock)

- A full-screen `surface` with a large animated MaterialShape lock glyph and an "Unlock ZapFast" button. The biometric prompt opens automatically.

## 12. Non-functional requirements

Reference devices: **OnePlus Nord CE 4** (crDroid), the main test and acceptance device, kept connected over USB debugging; and **Moto Edge 40 Neo**, which gets periodic full test passes. Both are arm64 with 120 Hz displays.

| ID | Category | Requirement | Measure |
|---|---|---|---|
| NFR-1 | Startup | Cold start to an interactive chat list ≤ **1.0 s** (P50), ≤ 1.5 s (P90) | Macrobenchmark `StartupTimingMetric` with a Baseline Profile. Provisional: confirmed at M1 |
| NFR-2 | Scrolling | Chat list and conversation scroll at ≤ **1% janky frames** at 120 Hz | Macrobenchmark `FrameTimingMetric` |
| NFR-3 | Open chat | Tap → first bubbles drawn ≤ **250 ms** for a cached chat | Macrobenchmark custom trace |
| NFR-4 | Memory | Idle with the UI in the background ≤ **150 MB** PSS; foreground browsing ≤ **350 MB** PSS | `dumpsys meminfo` |
| NFR-5 | Battery | Idle connected in the background ≤ **3% per 24 h** on top of the baseline (screen off, Wi-Fi) | Battery Historian / `dumpsys batterystats` over 24 h. Provisional: confirmed at M4 |
| NFR-6 | Delivery latency | Background message → notification ≤ **2 s** median on a good network | Manual test with timestamps |
| NFR-7 | Reliability | Zero lost outgoing messages across app kill, reboot or network loss (pending sends retry) | Fault-injection tests, local logs |
| NFR-8 | APK size | Release arm64 APK ≤ **45 MB** | CI size check |
| NFR-9 | Security | Archive encrypted; archive key wrapped by a non-exportable Keystore key; no backups; no telemetry; redacted logs | Code review checklist, tests |
| NFR-10 | Accessibility | TalkBack full coverage of P0 flows; 200% font scale with no clipping | Manual audit, screenshot tests at 2× font |
| NFR-11 | Calls | Call setup ≤ 3 s after answer; no audible echo on earpiece, speaker or Bluetooth in the TRD TR-6 device matrix | Manual test matrix |
| NFR-12 | Upstream sync | Rebasing the core fork on upstream `main` takes ≤ 1 hour/month | Process in TRD §4.5 |

## 13. Milestones and release plan

The schedule assumes one developer working part-time, with AI assistance. Estimates are rough; scope is fixed and dates float.

Pre-releases are tagged `v0.<minor>.<patch>` and published as GitHub pre-releases; Obtainium tracks them. The first full release, after the last build-order item, is `v1.1.0` (owner, 2026-12-06).

| Milestone | Content | Exit criteria |
|---|---|---|
| **M0 — Toolchain spike** (1–2 wk) | WSL2 Rust build of core-only zapfast for `aarch64-linux-android` (SQLCipher and OpenSSL included), the UniFFI bridge, an empty Compose app loading the `.so`, CI skeleton | APK installs; core starts; `LinkStatus` events arrive in Kotlin |
| **M1 — Link and list** (2–3 wk) | Onboarding, pairing code and QR, Keystore-backed archive key, foreground service, chat list (read-only), theme foundation (color, type, shape, motion) | Linked to the real account; chat list matches the archive; survives restart |
| **M2 — Conversation** (3–4 wk) | Bubbles, formatting, history paging, composer, replies, reactions, edits, deletes, receipts, presence, drafts, link previews | Daily text messaging works |
| **M3 — Media and voice** (3–4 wk) | Photos, videos, documents, viewer, auto-download, voice record and playback, share target | P0 media and voice requirements pass |
| **M4 — Notifications and system** (2 wk) | MessagingStyle notifications, inline reply, read sync, shortcuts, deep links, battery onboarding | NFR-6 met; overnight soak shows no disconnect |
| **M5 — Rich features** (3–4 wk) | Stickers, GIFs, polls, interactive messages, groups and admin, labels, starred, pinned, search, archive, locked chats, app lock, Updates tab | Every P0/P1 item in M5's content is done |
| **M6 — Calls** (4–6 wk) | Telecom integration, voice calls, then video calls, PiP, proximity | 1:1 voice and video calls work against the phone and desktop |
| **M7 — Export, settings, polish** (2–3 wk) | Chat export, all Settings, diagnostics, empty and error states, motion polish, accessibility audit | §14 checklist passes |
| **M8 — Hardening and v1.1.0** (2 wk) | Benchmarks plus a Baseline Profile, a 7-day soak, bug bash, release pipeline | `v1.1.0` tag; Obtainium installs and updates |

Pre-releases are tagged `v0.<milestone>.<n>`, for example `v0.3.2` during M3, and published as GitHub pre-releases so Obtainium can track them if asked.

## 14. v1 (`1.1.0`) acceptance criteria

1. All P0 and P1 requirements in §9 are implemented and manually verified on the OnePlus Nord CE 4, with a full pass on the Moto Edge 40 Neo before the release.
2. NFR-1 through NFR-10 are met; NFR-11 holds for 1:1 calls.
3. A 7-day daily-driver soak test passes: no lost messages, no unrecoverable disconnects, no crashes in P0 flows.
4. Design review: every screen passes DESIGN.md §13 in light and dark; top-level screens and the conversation also render at 2.0× font and in AMOLED without clipping. Golden images are committed.
5. CI is green: Rust tests, unit tests, screenshot tests and instrumented tests. The release workflow produces a signed arm64 APK with a SHA-256 checksum.
6. Logs audited: no message content, numbers, keys or pairing payloads at release log levels.

## 15. Risks and mitigations

| ID | Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|---|
| R-1 | WhatsApp suspends the account for using an unofficial client | Low–Med | High | Accepted by the owner. No automation; behave like a normal companion; consider testing on a secondary number first. |
| R-2 | A WhatsApp protocol change breaks `whatsapp-rust` | Med | High | Track upstream closely; monthly (or on-breakage) core fork rebase; pinned commits. |
| R-3 | OEM/ROM kills the foreground service | Med | High | Battery exemption, `remoteMessaging` FGS type, restart on boot and update, watchdog. crDroid is AOSP-like (lower risk). |
| R-4 | Cross-compiling SQLCipher + OpenSSL from Windows | High (native) / Low (WSL2) | Med | WSL2 and Linux CI only (D-24). |
| R-5 | Call audio quality: echo or latency on Android | Med | Med | Platform voice-communication path with hardware AEC/NS, plus the core's AEC as fallback (TRD §7.10). |
| R-6 | Video-call CPU or thermal load with software H.264 (openh264) | Med | Med | Cap at 480p/15–24 fps at first; MediaCodec hardware codec as a v1.x optimization. |
| R-7 | Expressive APIs still experimental (`MaterialShapes`, `LoadingIndicator`) change | Med | Low | Wrap them in the design-system module (`core:designsystem`) so API churn touches one place. |
| R-8 | The core's ~200-variant Command/Event surface makes the FFI large | High | Med | Curated, hand-written mirror types for only the variants Android uses, with exhaustive matches so a new upstream variant breaks the build until it is mapped (TRD §5.2). |
| R-9 | Linked device logged out after the primary is inactive about 14 days | Low | Med | Clear relink UX (F-ONB-8); local archive kept or wiped at the user's choice (F-ONB-8). |
| R-10 | The local archive cannot be recovered: a ROM reflash invalidates the Keystore key, a lost signing key forces a reinstall, and there is no downgrade | Med | Med | Accepted. Relink and re-sync recent history from the phone; keep the signing key in two offline places (TRD §11.3); export chats worth keeping. |

## 16. Future and out of scope

- **v1.x candidates:** multiple accounts; hardware video codec; tablet two-pane layout; Hindi and Gujarati UI; a home-screen widget for unread chats; Wear OS notification polish.
- **Blocked on core:** see §7.3. A Status section in Updates, once the core supports status.
- **Never:** bots, scheduling, bulk messaging, APIs, bridges to other networks, telemetry.

## 17. Change control

- Any change to a locked decision (D-xx) or a priority is made by editing this PRD in a pull request titled `PRD: …`. Add a dated line to the changelog below.
- New features get IDs in the right §9 area before implementation starts.
- The TRD must be updated in the same PR when a PRD change affects the technical design, and DESIGN.md when it affects how a screen looks.

### Changelog

| Date | Version | Change |
|---|---|---|
| 2026-11-29 | 1.0 | Initial locked PRD |
| 2026-11-29 | 1.0.1 | EGM review fixes F1–F15, approved by the owner (`docs/egm/PRD/goldfish_review_report.md`): rejected options in D-05/D-12; P0 blocks v1.0.0; design acceptance via DESIGN.md §13; F-UPD-3 removed (moved to §16); NFR-1/5 provisional, NFR-7/9/11 tightened; scope of "everything the core supports"; glossary; locked-chat shortcuts; "visible" defined; F-SEC-1 boundary; R-10; M5 exit; wording fixes |
| 2026-11-29 | 1.0.2 | Owner's answers to the setup questions (TR-003 to TR-020): DESIGN.md named a source of truth and owner of all visual values (§10–§11 now point to it); in-call background is the rotating SoftBurst; topology is a second phone that also runs the official app as a companion (§4.2, D-07, new F-NOT-11); principle 2 loosened (received-link previews, trending GIFs, OSM tiles, all through the proxy); F-CHL-5 Favorite and Labels in overflow; D-25 allows `ShareActivity` and `IncomingCallActivity`; R-8 hand-written mirrors; reference devices; priorities aligned to P0 (F-ORG-3/5, F-CON-2, F-GRP-5, F-CNV-10, F-SET-9, F-NOT-9, F-SEC-7); new P1 rows F-CHL-12–14, F-MED-12, F-UPD-5, F-CAL-11–13, F-SEC-9, F-SET-12–13, F-CON-4; [VERIFY@M0] on F-ACT-3 and F-CON-1; §11.5 Status placeholder removed |
| 2026-11-29 | 1.0.3 | D-06: the repository is `Mrunal-Shah7/whatsapp-expressive` (owner, permanent); the core fork is `Mrunal-Shah7/zapfast` (D-06, glossary) |
| 2026-12-01 | 1.0.4 | F-ACT-3's copied-text format and F-CON-1's name order written in as the core has them, replacing their `[VERIFY@M0]` notes (change 004, TR-025; owner's answer to spec 004 Question 2) |
| 2026-12-07 | 1.0.5 | Releases (change 008, TR-031; owner approved the wording in PR 16, 2026-12-07): D-06 the repository is public; §13 `v0.x` pre-releases, the first full release is `v1.1.0`, M8 exit `v1.1.0`; §14 heading v1 (`1.1.0`); P0 definition and M8 name say v1.1.0 (owner, 2026-12-07) |
| 2026-12-22 | 1.0.6 | §8 navigation: a share from another app sends from a sheet and stays in that app; links and shortcuts still open a Conversation (change 030, TR-057; owner accepted spec 030, 2026-12-22) |
| 2026-12-22 | 1.0.7 | Locations without map tiles (change 035, TR-062; owner's answers to intent 035 questions 1 and 4 and spec 035 question 3): principle 2 drops OpenStreetMap tiles; F-CNV-13 says view-once reaches only the primary phone; F-CNV-15 and F-CMP-13 use the sender's map picture or ZapFast's drawn map card, and F-CMP-13 sends nothing without precise location; F-SEC-7 drops view-once viewing (spec 035 EGM review) |
| 2026-12-24 | 1.0.8 | Message actions (change 022, TR-049; owner approved the three edits, 2026-12-24): F-ACT-1 the quick bar's "+" comes with build-order item 19; F-ACT-2 part of a text is copied from the "Select text" sheet; F-ACT-4 Save and Share are in the selection's overflow menu |

## 18. Glossary

| Term | Meaning |
|---|---|
| Core | The ZapFast Rust library (backend worker, archive, model, calls) compiled without its desktop UI |
| ZapFast desktop | The upstream desktop client `crmne/zapfast` (Rust, MIT), whose core this app reuses |
| `whatsapp-rust` | The WhatsApp protocol library ZapFast desktop is built on; fixes reach this app through an upstream ZapFast release and a fork rebase (TRD §4.5) |
| Fork | `Mrunal-Shah7/zapfast`, branch `android-core`: upstream `main` plus the Android patch set |
| Companion / linked device | A secondary WhatsApp client linked to the primary phone's account |
| Primary | The phone where the official WhatsApp app owns the account |
| M3E | Material 3 Expressive |
| FGS | Android foreground service |
| FFI | Foreign function interface between Rust and Kotlin (UniFFI) |
| Archive | ZapFast's encrypted SQLite (SQLCipher) message store |
| Pairing code | The 8-character code used to link without scanning a QR |
