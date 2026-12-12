# Build note: the owner's chats, read-only, in the app's main shell (TR-038)

Branch `feature/chat-list`, from `main` (`3acb2c5`'s base, then `d53ba70` merged in). Built 2026-12-12 to 2026-12-13. Merged as [PR 28](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/28) (merge `571d349`, 2026-12-13).

## Problem

A linked install opened on change 007's placeholder Home, which showed no chats. Build-order item 7: the owner's
chats, read-only, pinned first, with the connection subtitle and the app's four-destination shell
([spec](spec.md), revisions 1 to 3).

## Cause

A feature: the bridge did not carry chats, and the app had no chat list or main shell.

## Change

- **Bridge (`rust/zapfast-ffi`):**
  - `chats.rs`: the core's `Chats`, `ChatUpdated`, `ChatRemoved` and `Typing` turned into `FfiChat` and
    typing events; archived, locked, channel, status and never-messaged chats dropped; the content kind worked out
    from the core's labels; seconds to milliseconds; the mute's end carried (revision 2).
  - `api.rs`, `map.rs`: the new events, and `FfiCommand::SetOnline` (revision 3), exposed.
  - `logging.rs`: `scrubbed` masks WhatsApp IDs and runs of 7 or more digits in the core's non-protocol log lines.
  - `tests.rs`: the list rules, the mapping, the text forms (AC-19), `SetOnline`, the masking.
- **`core:model`:** `ChatSummary` and its parts; text forms show counts and flags only.
- **`core:bridge`:** `RealCoreBridge` keeps the chat map and passes typing; the sink split into `onLink` and
  `onChatEvent`.
- **`core:data`:** `ChatOrder` (pinned first, then newest), `DefaultChatRepository` (the ordered list, typing with
  its 12 s expiry, `reconnect`, `setOnline` sent while the core runs and again on each start), `ZoneProvider`.
- **`core:designsystem`:** `ZapLargeTitleBar` (collapsing large title with a fading subtitle slot),
  `ZapPullToRefresh`; `ShapeAvatar` builds its morph only for a hero and its initials style once per size.
- **`core:testing`:** `SampleChats` (the design mocks' eight chats), `FakeChatRepository`, `FakeCoreBridge`'s chats and
  typing, `MainDispatcherRule` moved here.
- **`feature:chats`:** `ChatsViewModel`, `ChatRows`, `TimeLabel` with shared `TimeFormats`, `RowDescription`,
  `ChatRow`, `ChatsScreen`, strings; unit, Compose and Roborazzi tests.
- **`feature:onboarding`:** `HomeKey` becomes `MainKey`, drawn by the app; Home, its strings, tests and images removed.
- **`app`:** `shell/MainShell.kt` (Chats, Updates, Calls, Settings under `ZapNavBar`, Navigation 3 with plain keys),
  `shell/Placeholder.kt`, `shell/PresenceViewModel.kt` (`ShowOnline`), `MainActivity`.
- **Docs:** spec revisions 1 to 3, plan "Decided while building", system reviews 01, 02 and 10, the system map,
  `CLAUDE.md`'s counts, triage, the index, the handover. PR 25's merge recorded (TR-037).

## How it was checked

- **Commands** (2026-12-13, after the last code change):
  - `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug`: `BUILD SUCCESSFUL`; lint warns only
    `GradleDependency` (3) and `NewerVersionAvailable` (9); 282 tests in 60 classes, 0 failures; 142 images compared.
  - `.\gradlew :app:assembleDebug :app:assembleRelease`: `BUILD SUCCESSFUL`.
  - Rust in WSL: `cargo fmt --all --check` clean, `cargo clippy --locked --all-targets -- -D warnings` clean,
    `cargo test --locked` 29 passed; `.\scripts\wsl-build-core.ps1` built `libzapfast_ffi.so` and the bindings.
  - `node scripts/check-docs.mjs`: `docs: no findings`.
  - New tests: Rust `chats` rules, `set_online_becomes_the_core_command`, `log_lines_lose_jids_and_numbers`;
    `ChatSummaryTest`, `ChatOrderTest`, `ChatRepositoryTest`, `ZapLargeTitleBarTest`, `ZapLargeTitleBarScrollTest`,
    `ZapPullToRefreshTest`, `TimeLabelTest`, `ChatRowsTest`, `RowDescriptionTest`, `ChatsViewModelTest`,
    `ChatsScreenTest`, `ChatsScreenshotTest`, `MainShellTest`, `PlaceholderScreenshotTest`.
- **Hands-on** (debug build over the existing 0.1.0 install, OnePlus by USB, the owner's real account, link kept):
  - **Open (AC-20):** opens straight on Chats with the real list, the pinned self-chat on top, no subtitle while
    connected. The owner compared it with WhatsApp on the primary phone: same chats, same order.
  - **A message (AC-21):** the owner sent "Hi" in a chat they named; it moved to the top of the unpinned chats with
    the preview and time, and the unread badge showed until the owner read it on the primary phone. "typing…" did not
    show: WhatsApp sends typing only to an online device. Spec revision 3 adds online while on screen;
    with it (release build, 2026-12-13) the owner typed from the other side and "typing…" showed and cleared.
  - **Connection (AC-22):** airplane mode on with Wi-Fi off showed "Waiting for network…" over the list; a cold start
    offline showed the archive's chats with "Waiting for network…"; with the network back the subtitle went away once connected
    (the "Connecting…" step was too short to catch in a screenshot; `ChatsViewModelTest` covers it). A pull
    at the top showed the indicator, which cleared.
  - **Scroll (AC-23):** the title collapses to 64 dp and the nav bar hides on the way down; both return on the way up.
    The owner felt a stutter on the debug build (3 % janky frames, 99th percentile 20 ms, `dumpsys gfxinfo` over 8
    flings). After the row work: 2 to 4 % warm on the debug build. On the release build (signed locally with the debug key,
    installed over the app with the link kept): 0 to 0.1 % janky frames, 99th percentile 7 ms over three runs; the
    owner scrolled it and found it smooth.
  - **Tabs:** Updates, Calls and Settings show their lines; Back from Settings returns to Chats; Back from Chats leaves
    the app.
  - **Logs (AC-24):** the app's own lines carry no chat data. The core's debug receipt lines carried chat JIDs and
    numbers (they predate this change); now masked (AC-27, a Rust test). The release build's logcat during the recheck (749 lines): no ID, no run of
    7 digits, no crash. The masking itself was not seen on a debug build on the phone.
  - **The way back:** the network put back (airplane off, Wi-Fi on, as before); the app left linked, with the
    locally signed release build installed (a debug install over it keeps the link, same key).
  - **Awkward data:** the owner's list has long group names, a number with no name, a muted group with a sender prefix
    and the self-chat; each showed as the spec says (ellipsis, the person icon, the mute icon, "You").
- **Run log:** none.
- Test data created was removed: none created; the message was the owner's own.

## Found while building

- The title bar never collapsed on the phone: `collapsedFraction` read a plain field before the observed offset.
  Fixed; `ZapLargeTitleBarScrollTest` and `ChatsScreenTest.titleCollapsesOnScroll` failed before the fix.
- Android dropped the trailing space of "You: " (quoted now; `RowDescriptionTest`).
- The 2× font badge clipped its digits (it grows now; `Chats-dark-font200`).
- "typing…" never showed on the real account: spec revision 3.
- The core's debug lines wrote JIDs and numbers to logcat: masked (AC-27).
- The list stuttered on the debug build: less work per row.
- A command sent at the instant the core started could be dropped (`RealCoreBridge.send` before `core` was set),
  which would have left the owner offline and typing hidden for that whole session; found by review. Commands sent
  while starting now wait for the start; `RealCoreBridgeTest.aCommandSentWhileTheCoreStartsIsNotDropped`.
- The merge of `origin/main` (`75ea20a`) left conflict markers in `docs/README.md` and `docs/handover.md`; found by
  review and resolved.

## Not checked

- One-to-one "typing…" may need the presence subscription the core makes when a chat is opened (item 9).
- The instrumented tests were not run on the phone for this change (nothing in them changed); CI runs them on its
  emulator.
- `ShowOnline`'s lifecycle (online on start, offline on stop, offline when its view model is cleared) has no
  automated test; it was seen working only through "typing…" appearing on the phone (AC-26's repository half is
  tested).
- The masking of the core's debug lines (AC-27) is held by the Rust test; a debug build's logcat on the phone was not
  read after the change (the release build's was: clean).
- `Event::BlocklistMapped` shares the `Chats` arm in `map.rs` but has no test of its own: building one needs the
  core's blocklist state types.
- The masking takes any run of 7 or more digits, so timestamps and some message ids are masked too, and a number
  written with separators (`+1 (555) 000-1111`) is not; the core does not log numbers that way today.
- TalkBack was not walked on the phone; the row's spoken text is checked by `ChatsScreenTest` (AC-25).
- The images match the mocks apart from the deviations the pull request lists; the owner approves them there.

## Way back

Revert the merge. The app then opens on change 007's Home again; nothing is stored by this change, so no data needs
undoing. The owner shows online only while the app is on screen; after a revert the app never announces online.
