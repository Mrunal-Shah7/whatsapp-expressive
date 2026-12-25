# Plan: voice calls

**Status:** Agreed (owner, 2026-12-24)
**Triage:** [TR-068](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/calls-bridge`, then
`feature/calls-data`, from `main`; part 2 on `feature/calls-screens` (see "Two parts")
**EGM review:** plan 2026-12-24: 4 blocker, 53 major, 35 nit; 90 fixed, 0 contested, 2 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 21, this plan holds only what the UI overhaul does not touch (CLAUDE.md, the cycle, rule 10).

- **Part 1, this plan:** the two fork pull requests, the bridge's call commands, events and audio functions, the
  log scrubber, the model types, the call rules (placing, ending, hold, notes, quick replies, phone-only calls, routes,
  echo flags, loudness), the Calls list's data with its deletions and the badge, the missed-call rules, the audio
  engine, the Telecom adapter, the call service class, the notification builders, the poster and the channels'
  definitions, and the strings they use. Nothing in part 1 registers a service, creates a channel, posts a
  notification, registers with Telecom, starts a collector or changes a manifest, so nothing new shows and nothing
  rings.
- **Part 2:** the call screen, the ringing screen and its activity, the Audio sheet, the return bar, the Calls tab,
  New call, the full-screen card, the which-app sheet, the call buttons in the conversation and contact info,
  starting the rules and the service, the channels, the manifest, the `DESIGN:` pull request for DESIGN §11, the
  screenshots and the hands-on runs. "Part 2" lists what it will hold; it goes back to the owner before it is built.
- **When:** part 2 is written once the overhaul is done and items 14, 16 and 21's part 2 have merged. Building either
  part starts after that, in the owner's own Claude Code session; nothing is built in this environment (owner,
  2026-12-22).

**Words used here.** A **frame** is 960 samples of 16 kHz mono 16-bit sound, 60 ms (the core's `FRAME_SAMPLES`);
Android's "frame" (one sample per channel) is written "sample". **This phone** is the phone ZapFast runs on; **the
primary phone** is the owner's main phone with WhatsApp. `calls.rs` is `core/zapfast/src/calls.rs`; `worker/calls.rs`
is `core/zapfast/src/backend/worker/calls.rs`; other fork paths are from `core/zapfast/src/`.

### What part 1 needs from earlier items

- **Item 13's part 1** (plan PR 58, agreed): `:core:data` depends on `:core:media` (028 plan, "Modules"). So nothing
  in `:core:media` may use a `:core:data` type; shared call types live in `:core:model`.
- **Item 14's part 1** (plan PR 59, agreed): `AppSound` and `SoundOwner` (a call claims the sound), `VoicePlayer` and
  `VoiceRecorder`, and `EarpieceRouter` (its proximity half moves to a shared class, "Shared with item 14").
- **Item 15's part 1** (plan PR 60, agreed): `KnownChat` (`locked`) and `CoreBridge.known`, for locked chats.
- **Item 16's part 1** (plan PR 76, agreed): `:core:notifications` with its Hilt setup (it depends on `:core:data`),
  the live-only rule and `FailedSends` (a failed quick reply posts "Message not sent" with no new code), and its
  open-a-chat intent extras on `MainActivity`. `AppForeground` and `VisibleChat` already exist in `:core:data`.
- **Item 21's part 1** (plan PR 89, agreed): `AvatarRepository.photos`, the F-CON-1 name rule and first names
  (`data/Names.kt`), and `ContactRepository` for part 2's New call. Blocked people come from `CoreBridge.blocked`.
- **Spec 018's sending:** `ComposerRepository.send(chat, text, quoteId = null, card = null)`, as item 16's Reply
  uses it.
- **Item 23** (change 038, spec not yet merged): app lock and Locked chats. This plan's part 2 implements the full
  `UnlockGate`, using item 23's app lock when that has been built.

### What the fork already does (the fork's `android-core` at f3e6f0b)

Checked for the spec's "Core behaviour checked" and for this plan:

- **Placing:** `Command::StartCall { chat, video, generation, cancel }` (`backend.rs` 559) runs `start_call`
  (`worker/calls.rs` 227). A group chat goes to `start_group_call` (with group calls off, `not_placed()` with no
  error, 234-244). For a person it refuses a blocked contact, a call already up and no connection, each with
  `CallUpdate::not_placed()` (phase `Failed`, outcome `Failed`, `calls.rs` 255); the blocked and not-connected
  refusals also send `Event::Error` with English text ("Unblock this contact to call them.", "ZapFast is not
  connected to WhatsApp"), and the busy one sends none. An `Err` from placing sends "The call could not be started:
  {error}" (305-311). Then `emit_call_devices` lists the devices (272, its `DeviceList` also used for the camera) and
  `Call::place` opens them (`calls.rs` 1971, 2004). The `cancel` flag is read once, right after `Call::place`
  returns (`worker/calls.rs` 283-292).
- **Generations:** one counter, `calls::next_generation()` (`calls.rs` 1705-1711), numbers every call: the desktop
  window takes one before `StartCall` (`app/calls.rs` 389), and `Call::ringing` takes one for an incoming call
  (`calls.rs` 2080). So placed and incoming calls never share a number if the app also takes them from it.
- **Audio:** `AudioInput::spawn` and `AudioOutput::spawn` (`call_audio.rs` 575, 894) hand the engine a
  `Receiver<Vec<i16>>` and a `Sender<Vec<i16>>` of frames (`RATE`, `FRAME_SAMPLES`, 34-36). Behind them, cpal devices
  open through fastframe-audio, and `echo::Canceller` (`call_audio/echo.rs` 251-357) drains the far end that the
  speaker's `Tap` (an f32 `Monitor`, 68-123) records, calls `Chain::render`, and runs `Chain::capture(chunk,
  hint_ms)` (`call_audio/chain.rs` 302) per 10 ms chunk with a hint from the device clocks' latency.
  `ChainSettings { aec3, noise_suppression, gain_control }` (chain.rs 33) sets the stages; `aec3` is a config, and
  `Chain::new` always builds the echo canceller (237-276); the high-pass filter is always on. They are spawned at
  `place` (`calls.rs` 2004), `join_link` (2140), `place_group` (2237) and `answer` (2664).
- **Devices:** `emit_call_devices` (`worker/calls.rs` 124) and `reconcile_call` (935) list and re-check devices;
  `unavailable` (`call_audio.rs` 299) refuses a call with no microphone or speaker.
- **Ringing:** `call_signaling` (`worker/calls.rs` 747): a group offer with group calls off goes to
  `ring_on_phone_only` (845), which keeps the call in `phone_only_calls` (at most `MAX_PHONE_ONLY_CALLS`, 4; the
  oldest is dropped with no event, 862-865, 1009-1011), sends nothing and emits `Event::PhoneOnlyCall`; its end comes
  as another `PhoneOnlyCall`, not live, from `phone_only_changed` (875-883). Phone-only calls never lapse on their own.
  A second offer while busy gets a real `<reject>` (780-799); a 1:1 offer rings (`Call::ringing`, `Event::Call`).
  `GROUP_CALLS_ENABLED` is `true` today (`calls.rs` 1622), so group offers ring here in today's core build.
  `rings_in(chat, group)` is the core's mute-and-block check for whether a chat's call may ring.
- **The call update** (`CallUpdate`, `calls.rs` 161): `generation`, `chat`, `direction`, `video`, `phase`, `started`
  (an `Instant`), `muted`, `video_requested`, `outcome`, `peer_audio` (`Silent(reason)`: audio arrives and does not
  become sound; `Stalled`: none arrives, 152-157), `group`. The spec's AC-4 labels these two the other way round in
  its brackets; this plan goes by the spec's words ("Document edits"): `Stalled` shows "No sound is arriving from
  {first name}", `Silent` shows "{first name}'s audio isn't getting through".
- **Answering:** an `Err` while answering abandons the call (an update with outcome `Failed`) and also sends "The call
  could not be answered: {error}" (`worker/calls.rs` 504-510).
- **Held back during privacy recovery:** `Worker::emit` drops `Event::Call`, `Event::PhoneOnlyCall` and
  `Event::CallDevices` until the archive's locks are known (`backend/worker.rs` 2142-2177), and replays only the
  current call afterwards. A refused call's `not_placed()` in that window is lost.
- **The call log:** `LoadCallLog` answers `Event::CallLog(Vec<Message>)`, newest first, at most 500; each message's
  `Content::Call { video, status, duration, group, participants }` (`model.rs` 927) and `from_me` say the rest.
  New entries arrive as `Messages`; `retire_local_call_twins` (`worker/calls.rs` 1112) removes ZapFast's own entry
  when the primary phone's copy arrives within `CALL_ENTRY_WINDOW` (120 s), which reaches the app as a removal.
- **Silenced callers:** the core keeps no Calls privacy setting between reads (fetched on demand,
  `backend/worker.rs` 757-821) and offers carry no silenced mark, so it cannot tell a silenced caller's offer from
  another (plan question 2).
- **Logs:** `[CALL]` lines carry `call_id=` at info level; `logging.rs`'s `scrubbed`
  (`rust/zapfast-ffi/src/logging.rs` 50) masks JIDs and runs of seven or more digits only.
- **The bridge today** maps none of the call commands or events (`map.rs` 162-173, 515-519). `map::command` is a free
  function, and `ZapCore::send` (`core.rs` 85-91) forwards every result after `debug_assert!(map::exposed(…))`.
  The constructor is `ZapCore::start`, whose `spawn` sets the keyring store and starts the backend (`core.rs` 130-175);
  a `ZapCore` can start again in the same process after `shutdown`. `FfiContent::Call { video, missed, length }`
  (`api.rs` 419) keeps the conversation's call rows, and this plan leaves it as it is.

### Fork requirement

Two fork pull requests on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md). This repository moves its submodule pointer once, in the bridge pull request, after both have merged.
Desktop behaviour stays unchanged: every change is behind `#[cfg(not(feature = "desktop"))]` or a switch the desktop
never sets.

**Fork pull request 1, the audio seam (any time).** Touches `call_audio.rs`, `call_audio/seam.rs` (new),
`call_audio/echo.rs`, `call_audio/chain.rs` and `worker/calls.rs`'s device functions only.

1. **`call_audio/seam.rs`:** `pub struct CallAudioSeam`, made with `pub fn install() -> Arc<CallAudioSeam>`, which
   returns the one already installed if there is one (`OnceLock::get_or_init`), and read with
   `installed() -> Option<Arc<CallAudioSeam>>`. It owns one processing thread (`zapfast-call-audio`) and three bounded
   queues of four frames. The app-facing methods only copy a frame in or out and never wait (a full queue drops the
   oldest frame; the TRD §5 1 ms rule holds):
   - `push_mic(frame: &[i16])`: queues the frame (padded with zeros if short, cut if long).
   - `pull_speaker() -> Vec<i16>`: the next ready frame, or 960 zeros. One `Vec` per call is the only allocation.
   - `played(frame: &[i16], delay_ms: u32)`: queues what the app just played and keeps `delay_ms` in an atomic.
   - `set_effects(phone_echo: bool, phone_noise: bool, phone_gain: bool)`: true means the phone's own stage is on, so
     the core's same stage is off. Stored in an atomic; the processing thread rebuilds its chain between chunks.
     Before the first call all three are false, so the core's chain runs in full.
   The processing thread, while a call is registered: writes each played frame into a seam-made `FarEnd` tap
   (configured at `RATE`, one channel, samples scaled by 1/32768 to f32); runs `echo::Canceller` on each microphone
   frame per 10 ms chunk with `delay_ms` as the hint in place of the device-clock latency; sends the result into the
   call's microphone channel (`try_send`, dropped when full); and moves the call's speaker frames to the ready queue.
   With no call registered it drops microphone and played frames.
2. **`call_audio/echo.rs`:** `Canceller` takes its hint from a source the caller gives (the device clocks, as now, or
   the seam's `delay_ms`); the desktop passes the device clocks.
3. **`call_audio/chain.rs`:** `ChainSettings` gains `echo_canceller: bool` (default true); `capture` skips the echo
   canceller's block processor when it is false. Noise suppression and gain control already switch on their settings.
4. **`call_audio.rs`:** `AudioInput::spawn` and `AudioOutput::spawn` gain a seam branch: when `seam::installed()` is
   some, they hand the engine the same channel types, register them with the seam as the current call's, and open no
   device. Dropping the `AudioInput` and `AudioOutput` (as the call ends) unregisters them. `microphones()` and
   `speakers()` answer empty and `unavailable()` answers `None`.
5. **`worker/calls.rs`:** with a seam installed, `emit_call_devices` returns an empty `DeviceList` without listing or
   emitting, and `reconcile_call` skips its device part (no lost-device check).
6. **Tests in the fork** (`--no-default-features --features core`): `seam_frames_reach_the_engine_and_back`,
   `seam_pads_and_cuts_frames`, `seam_drops_frames_with_no_call`, `seam_methods_never_wait_on_a_full_queue`,
   `seam_install_twice_keeps_the_first`, `seam_opens_no_device_when_placing_ringing_or_reconciling` (a fake device
   layer that fails on open), `muted_frames_reach_the_peer_as_silence_through_the_seam`,
   `seam_far_end_feeds_the_canceller` (a played tone is cancelled from a microphone frame carrying its echo),
   `seam_effects_turn_stages_off` (each flag, the high-pass kept), `seam_unregisters_when_the_call_ends`; the
   existing call audio tests under `--features desktop`, unchanged.
7. **Checks:** `cargo clippy` and `cargo test` for both feature sets, as the fork's CI does.

**Fork pull request 2, calls that ring on the phone only (rebased on any fork change from items 13 to 24 that merges
before it).** Touches `backend.rs`, `backend/worker.rs`'s command dispatch, `worker/calls.rs` and `calls.rs`.

1. **`backend.rs`:** `Command::SetCallRinging(bool)`, documented as "whether incoming calls ring on this device;
   off, every offer takes the phone-only path", default on; and, in the core build only,
   `Event::CallRefused { generation: u64, refusal: CallRefusal }` with `CallRefusal { Blocked, Busy, NotOneToOne,
   NotConnected, Failed }`.
2. **`calls.rs`:** `GROUP_CALLS_ENABLED` becomes `cfg!(feature = "desktop")`; new
   `VIDEO_CALLS_RING_HERE: bool = cfg!(feature = "desktop")` and
   `BUSY_RINGS_ON_PHONE_ONLY: bool = cfg!(not(feature = "desktop"))`.
3. **`worker/calls.rs`, ringing:** `call_signaling` sends an offer to `ring_on_phone_only` when the device does not
   ring (`SetCallRinging(false)`), when it is a group offer with group calls off (as now), when it is a 1:1 video offer
   and `VIDEO_CALLS_RING_HERE` is off, and when a call is up and `BUSY_RINGS_ON_PHONE_ONLY` is on (in place of the
   `<reject>`; the desktop keeps the reject). `ring_on_phone_only` takes the offer's `group` flag, checks
   `rings_in(&chat, group)`, and logs "rings on the phone only" with a reason word (`ringing_off`, `group`, `video`,
   `busy`) and no id.
4. **`worker/calls.rs`, refusals (core build only):** `start_call` sends `Event::CallRefused` with the generation
   before its `not_placed()`: `Blocked`, `Busy`, `NotConnected`, `NotOneToOne` (a group chat with group calls off),
   and `Failed` on the `Err` arm; it sends none of its `Event::Error`s. `answer_call`'s `Err` arm sends no
   `Event::Error`; its `Failed` update already ends the call. `CallRefused` is not on the list `emit` holds back
   during privacy recovery. The desktop build keeps today's errors and has no `CallRefused`.
5. **Tests in the fork:** `ringing_off_sends_offers_to_the_phone`, `a_video_offer_rings_on_the_phone_only_in_core`,
   `a_second_offer_rings_on_the_phone_only_in_core_and_is_refused_on_desktop`,
   `group_offers_ring_on_the_phone_only_in_core`, `a_phone_only_offer_takes_no_call_slot_and_sends_nothing`,
   `a_phone_only_call_is_logged_as_it_ends_with_a_phone_only_event`, `each_refusal_is_typed_with_its_generation`,
   `refusals_are_sent_during_privacy_recovery`, `the_desktop_keeps_its_error_texts`.
6. **Checks:** as pull request 1.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`:**
  - `FfiCommand::StartCall { chat: String, generation: u64 }`, `CancelCall { generation: u64 }`, `AnswerCall`,
    `DeclineCall`, `HangupCall`, `SetCallMuted { muted: bool }`, `LoadCallLog`, `SetCallRinging { rings: bool }`;
  - `FfiEvent::Call { call: FfiCall }`, `FfiEvent::PhoneOnlyCall { call: FfiCall }`, `FfiEvent::CallLog { entries:
    Vec<FfiCallEntry> }`, `FfiEvent::CallRefused { generation: u64, refusal: FfiCallRefusal }`;
  - `FfiCall { generation: u64, chat: String, incoming: bool, video: bool, group: bool, phase: FfiCallPhase,
    active_since_ms: Option<i64>, muted: bool, video_requested: bool, outcome: Option<FfiCallOutcome>, peer_audio:
    Option<FfiPeerAudio> }`; `active_since_ms` is `None` until `started` is set (before the call is active);
    `FfiCallPhase` mirrors `CallPhase`'s nine values; `FfiCallOutcome` mirrors `CallStatus`'s nine;
    `FfiPeerAudio { Silent, Stalled }` (the silence reason is not passed); `FfiCallRefusal` mirrors `CallRefusal`;
  - `FfiCallEntry { chat: String, id: String, incoming: bool, video: bool, group: bool, outcome: FfiCallOutcome,
    time_ms: i64, duration_secs: u64 }`;
  - the `Debug` arms print the variant, the phase and the outcome only; `FfiCall` and `FfiCallEntry` have hand-written
    `Debug`s that print neither the chat nor the id.
- **`core.rs`:** `ZapCore` gains `call_cancels: Mutex<HashMap<u64, Arc<AtomicBool>>>` (at most 4, the oldest
  dropped). `send` handles two commands before `map::command`: `StartCall` makes a flag, keeps it and sends
  `Command::StartCall { video: false, cancel, .. }`; `CancelCall` sets the flag for that generation and forgets it (an
  unknown generation does nothing) and sends nothing. `spawn` calls `seam::install()` before `Backend::spawn`.
- **`map.rs`:**
  - `command()`: the other call commands map one to one and are listed in `exposed()`. `JoinCallLink`,
    `SetCallCamera`, `SetCallMicrophone`, `SetCallSpeaker`, `SetCallCameraDevice` and `RefreshCallDevices` stay
    unmapped.
  - `event()`: `Call` and `PhoneOnlyCall` map through one `call()` function; `active_since_ms` is the wall clock now
    minus `started.elapsed()`; `group` is `update.group.is_some()`. `CallLog` maps each message with
    `Content::Call` to `FfiCallEntry` (`incoming` is `!from_me`, `time_ms` the message's timestamp in milliseconds)
    and skips any other content. `CallRefused` maps one to one. `CallDevices` and `CallVideo` stay dropped.
- **`audio.rs`** (new; TRD §3 names it for the call audio functions): `ZapCore` exports
  `call_next_generation() -> u64` (the core's `calls::next_generation()`), `call_push_mic(frame: Vec<u8>)`,
  `call_pull_speaker() -> Vec<u8>`, `call_speaker_played(frame: Vec<u8>, delay_ms: u32)` and
  `call_set_effects(phone_echo: bool, phone_noise: bool, phone_gain: bool)`, each passing to the installed seam.
  Frames cross as little-endian bytes (`Vec<u8>` is a Kotlin `ByteArray`; `Vec<i16>` would be a boxed `List<Short>`).
  `lib.rs` gains `mod audio;`.
- **`logging.rs`:** `scrubbed` also masks the value after `call_id=` and any run of 20 or more hexadecimal characters
  as `<id>`.
- **Tests (`tests.rs`):** `call_commands_map`, `cancel_call_sets_the_flag_for_its_generation_only`,
  `cancel_call_sends_nothing`, `call_update_maps_every_phase_and_outcome`, `call_active_since_is_wall_clock_or_none`,
  `phone_only_call_maps_with_group`, `call_log_maps_entries_and_skips_other_content`, `call_refusal_maps`,
  `next_generation_comes_from_the_core`, `audio_frames_pass_both_ways_as_little_endian_with_delay`,
  `muted_frames_reach_the_core_as_silence`, `debug_hides_call_ids_and_chats`, `scrubber_masks_call_ids`,
  `restart_keeps_one_seam`, and `the_core_answers_load_call_log` (item 15's core-running harness: a fresh archive
  answers an empty log).

### Modules

- **`:core:model`:** the call types, and the route and effect types the engine and the rules share.
- **`:core:bridge`:** the flows, the commands and `CallAudioPort`.
- **`:core:data`:** the rules with no Android call or audio classes, under `data/calls/`, and the quick replies'
  strings.
- **`:core:media`:** the audio engine, `EchoRule` and the shared proximity lock, under `media/call/` and
  `media/voice/`.
- **`:core:notifications`:** the call notifications, the poster and the channel definitions, under `notify/calls/`.
- **`:service`:** `CallService`, `TelecomCalls`, `CallRinging` and `ServiceCallIntents` (TRD §3 puts `CallService`
  here). `service/build.gradle.kts` gains `core:media` and `androidx.core:core-telecom` (item 16 already adds
  `core:notifications`).
- **`:feature:calls`:** nothing in part 1.

### Files that change

Part 1 only. Roots, under `android/`:

- `model/`, `bridge/`, `data/`, `testing/`, `media/`: `core/<name>/src/main/kotlin/com/xenostar/zapfast/core/<name>/`;
- `notify/`: `core/notifications/src/main/kotlin/com/xenostar/zapfast/core/notifications/`;
- `service/`: `service/src/main/kotlin/com/xenostar/zapfast/service/`.

Other paths are from the repository root. Tests sit under each module's `src/test/kotlin/`, in the same package.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of both pull requests |
| `rust/zapfast-ffi/src/api.rs`, `core.rs`, `map.rs`, `audio.rs` (new), `logging.rs`, `lib.rs`, `tests.rs` | "Bridge contract" |
| `model/Calls.kt`, `model/CallAudio.kt` | new: "Model" |
| `bridge/CoreBridge.kt` | edited: `val callUpdates: SharedFlow<LiveCall>`, `val phoneOnly: SharedFlow<LiveCall>`, `val callLog: SharedFlow<List<CallEntry>>`, `val callRefusals: SharedFlow<CallRefusalEvent>`, `val callAudio: CallAudioPort`, `fun nextCallGeneration(): Long` |
| `bridge/CallAudioPort.kt` | new: `interface CallAudioPort { fun pushMic(frame: ShortArray); fun pullSpeaker(): ShortArray; fun played(frame: ShortArray, delayMs: Int); fun setEffects(effects: Effects) }` |
| `bridge/RealCoreBridge.kt`, `bridge/CallMappers.kt` (new) | edited and new: the `onEvent` arms into four `MutableSharedFlow`s with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`; the port over the audio exports, packing `ShortArray` to little-endian bytes and back; `u64` generations as `Long` (they stay far below 2⁶³) |
| `testing/FakeCoreBridge.kt`, `testing/FakeCallAudioPort.kt` (new) | edited and new: `emitCall(…)`, `emitPhoneOnly(…)`, `emitCallLog(…)`, `emitRefusal(…)`; `callLogAnswer: List<CallEntry>` answered on `LoadCallLog`; a generation counter; the port records pushed and played frames and serves queued ones |
| `data/calls/CallRepository.kt` | new: "The live call" |
| `data/calls/CallNotes.kt`, `CallEnds.kt`, `CallHold.kt` | new: "Notes", "Ends", "Hold" |
| `data/calls/QuickReplies.kt`, `UnlockGate.kt`, `KeyguardUnlockGate.kt` | new: "Quick replies" |
| `data/calls/PhoneOnlyCalls.kt` | new: "Calls that ring on the phone only" |
| `data/calls/CallLogRepository.kt`, `CallDeletions.kt`, `CallTimes.kt` | new: "The Calls list" |
| `data/calls/MissedCalls.kt`, `CallsSeen.kt`, `CallsLifecycle.kt` | new: "Missed calls and the badge", "Unlink and link" |
| `data/calls/CallRoutes.kt` | new: "Routes" |
| `data/calls/CallsModule.kt` | new: Hilt bindings: `CallRepository` → `DefaultCallRepository`, `CallLogRepository` → `DefaultCallLogRepository`, `UnlockGate` → `KeyguardUnlockGate`; the two DataStores |
| `android/core/data/src/main/res/values/strings.xml` | edited: the quick replies ("Words") |
| `data/voice/AppSound.kt` (item 14) | edited: `SoundOwner.Call`, `release(owner)`; "Shared with item 14" |
| `data/voice/VoicePlayer.kt`, `VoiceRecorder.kt` (item 14) | edited: pause on a `Call` claim; `play` and `start` refuse while the owner is `Call` |
| `media/voice/ProximityLock.kt` (new), `media/voice/EarpieceRouter.kt` (item 14) | new and edited: "Shared with item 14" |
| `media/call/CallAudioEngine.kt`, `media/call/AudioIo.kt`, `media/call/Loudness.kt`, `media/call/EchoRule.kt` | new: "The audio engine", "Echo flags" |
| `media/MediaModule.kt` | edited: binds `CallAudioEngine`, `AudioIo` and `ProximityLock`; `EchoRule` with an empty `EchoOverrides` |
| `notify/calls/CallChannels.kt`, `CallNotifications.kt`, `CallIntents.kt`, `CallPoster.kt` | new: "Notifications" |
| `android/core/notifications/src/main/res/values/strings.xml` | edited: every notification string in "Words" |
| `service/calls/TelecomCalls.kt`, `CallService.kt`, `CallRinging.kt`, `ServiceCallIntents.kt`, `CallsServiceModule.kt` | new: "Telecom and the service" (not registered or started) |
| `android/gradle/libs.versions.toml`, `android/service/build.gradle.kts` | edited: `androidx-core-telecom`, the latest stable release at build time, recorded in `build.md`; "Modules" |
| `docs/system-review/04-media-voice-and-expressions.md`, `06-calls.md`, `08-notifications-and-system.md`, `09-settings-privacy-and-security.md`, `10-platform.md` | edited: the new files, the fork change, the planned-changes rows |
| `PRD.md`, `TRD.md`, `docs/changes/040-voice-calls/spec.md` | edited: "Document edits" |
| `CLAUDE.md` | edited: the test counts |
| `docs/changes/040-voice-calls/build.md`, `docs/handover.md`, `docs/triage.md` | new and edited, as every build does |

Migrations: none. Two new DataStore files (`call_deletions.pb`, `calls_seen.pb`) start empty.

### Model (`model/Calls.kt`, `model/CallAudio.kt`)

- `enum class CallPhase { Placing, Dialing, Ringing, Incoming, Connecting, Accepted, Active, Ended, Failed }`, the
  core's nine values. `isLive` is every phase but `Ended` and `Failed`; `isAnswered` is `Accepted` and `Active`.
- `enum class CallOutcome { Answered, AnsweredElsewhere, Missed, Declined, DeclinedElsewhere, Busy, Failed, NoAnswer,
  ConnectionLost }`.
- `enum class PeerAudio { Silent, Stalled }`; `enum class CallRefusal { Blocked, Busy, NotOneToOne, NotConnected,
  Failed }`; `data class CallRefusalEvent(generation: Long, refusal: CallRefusal)`.
- `data class LiveCall(generation: Long, chat: ChatId, incoming: Boolean, video: Boolean, group: Boolean, phase:
  CallPhase, activeSinceMs: Long?, muted: Boolean, videoRequested: Boolean, outcome: CallOutcome?, peerAudio:
  PeerAudio?)`.
- `data class CallEntry(chat: ChatId, id: String, incoming: Boolean, video: Boolean, group: Boolean, outcome:
  CallOutcome, timeMs: Long, durationSecs: Long)`.
- `CallAudio.kt`: `enum class RouteKind { Earpiece, Speaker, Bluetooth, Wired }`; `data class CallRoute(kind:
  RouteKind, name: String?)`; `data class PlatformEffects(echo: Boolean, noise: Boolean, gain: Boolean)` (each true
  when the phone's stage is attached and enabled on the capture session); `data class Effects(phoneEcho: Boolean,
  phoneNoise: Boolean, phoneGain: Boolean)` (true: the phone's stage runs, the core's is off).
- Every `toString` hides the chat and the id (F-SEC-8, AC-28).

### The live call (`CallRepository`)

`interface CallRepository`, `DefaultCallRepository(bridge, names, avatars, sound, @ApplicationScope scope, clock)`,
`@Singleton`, on the main dispatcher. It collects `bridge.callUpdates` and `bridge.callRefusals` from construction
(part 2 constructs it at start-up).

- **`val session: StateFlow<CallSession?>`:** `CallSession(call: LiveCall, who: CallWho, held: Boolean, note:
  CallNote?, end: CallEnd?)`; `CallWho(name: String, firstName: String, photo: AvatarPhoto?, locked: Boolean)`, from
  item 21's names and photos, or `locked = true` with no name or photo when `bridge.known` has the chat with
  `locked` (spec "Calls from locked chats"); a chat not in `known`, or `known` still `null`, is not locked. `null`
  when no call is up and the end display is over.
- **`fun place(chat: ChatId): PlaceResult`** (`sealed interface PlaceResult { NoButton; CallUp; NotConnected;
  Blocked(firstName); Placed }`): checks in order and sends nothing unless placed: `NoButton` (the id is not a person:
  it does not end `@s.whatsapp.net` or `@lid`, as the core's `ChatKind::from_id`; or it is one of `bridge.ownIds`),
  `CallUp` (a session is live), `NotConnected` (`connectionStatus(…)` is not `Connected`), `Blocked(firstName)` (in
  `bridge.blocked`), else `Placed`: a generation from `bridge.nextCallGeneration()`, a session at once with phase
  `Placing`, `AppSound.claim(SoundOwner.Call)`, and `StartCall`. A second `place` within the same session answers
  `CallUp`, so two taps place one call (AC-3). The microphone check is part 2's, before `place`.
- **`val placeErrors: SharedFlow<PlaceResult>`:** a refusal for the session's generation is sent here for part 2's
  snackbar: `Blocked` → `Blocked(firstName)`, `Busy` → `CallUp`, `NotConnected` → `NotConnected`, `NotOneToOne` →
  `NoButton`; the session is cleared at once with no end words, and the `Failed` update that follows for the same
  generation is ignored. `Failed` is not sent here: the session shows `CouldNotConnect`.
- **`fun end()`:** before the session is answered or `Dialing`, sends `CancelCall(generation)` and then `HangupCall`
  (the core reads the cancel flag only once, and `HangupCall` does nothing with no call), and clears the session at
  once with no end words (spec "End before it connects"); every later update for that generation is ignored. After,
  `HangupCall`; the session shows its end.
- **`fun answer()`, `fun decline()`:** each sends once per ringing session; the first of the two wins and the other
  does nothing (AC-11). `answer` claims the sound.
- **`fun setMuted(muted: Boolean)`:** while held, it changes only the kept value (see "Hold"); otherwise sends
  `SetCallMuted`; the session follows the core's `muted`.
- **`fun hold()`, `fun resume()`:** "Hold".
- **`fun callScreenShown(shown: Boolean)`:** part 2 says whether the call screen is open ("Ends").
- **Updates:** an update whose generation is not the session's is ignored, except a new `Incoming` call, which
  replaces an end on display (spec "Rules and edge cases"); a new `Incoming` while a call is live does not arrive (the
  core sends it to the phone only). Generations are the core's single counter, so placed and incoming never collide.
- **A call that never starts:** a session still `Placing` 15 seconds after `place` (the core sent nothing, as during
  privacy recovery) ends with `CouldNotConnect` and sends `CancelCall` and `HangupCall` (plan question 7).
- **Unlink and stop:** `bridge.state` reaching `Running(Unlinked)` or `Running(LoggedOut)` hangs up and clears the
  session at once, with no end words (AC-2). The core stopping while the session is live ends it with
  `ConnectionLost` if it was active, else clears it at once.
- **`val events: SharedFlow<CallEvent>`** for the service: `Started(session)`, `Answered`, `Ended(outcome)`, sent
  from every update, so no end is lost.

### Ends (`CallEnds.kt`)

`enum class CallEnd { CallEnded, NoAnswer, Busy, Declined, AnsweredElsewhere, DeclinedElsewhere, CouldNotConnect,
ConnectionLost }` from the outcome: `Answered` → `CallEnded`; `NoAnswer` and `Missed` → `NoAnswer`; `Failed` →
`CouldNotConnect`; `ConnectionLost` → `ConnectionLost` if the call was active, else `CouldNotConnect`; the rest by
name. A session in `Ended` or `Failed` shows its end for `END_SHOW_MS = 2_000`, then becomes `null`. These clear at
once with no end words, since the ringing screen only closes: an incoming call that ends before it is answered here
(`Missed`, `NoAnswer`, `Declined`), and `AnsweredElsewhere` and `DeclinedElsewhere` unless `callScreenShown(true)`.

### Notes (`CallNotes.kt`)

`sealed interface CallNote`: `Muted`, `NoSound(firstName)` (`Stalled`), `NotGettingThrough(firstName)` (`Silent`),
`WantsVideo(firstName)`. Only while the phase is `Active`. Several can stand at once; the newest to start shows, and
when it goes the newest still standing shows (plan question 3). While the call is held, `Muted` does not stand.

### Hold (`CallHold.kt`)

`HoldState(held: Boolean, keptMuted: Boolean)` with pure transitions, used by `CallRepository`:

- `hold()` (Telecom's `onSetInactive`): keeps the current mute, sends `SetCallMuted(true)` if not muted, sets
  `held`.
- `resume()` (`onSetActive`): sends `SetCallMuted(kept)` if it differs from the core's, clears `held`.
- `setMuted(m)` while held changes `kept` only; the core stays muted.
- A hold that outlives the call clears with it. The service watches `session.held` and tells the engine.

### Quick replies (`QuickReplies.kt`, `UnlockGate.kt`, `KeyguardUnlockGate.kt`)

- `interface UnlockGate { val locked: StateFlow<Boolean>; suspend fun unlock(): Boolean }`. Part 1's
  `KeyguardUnlockGate`: `locked` follows `KeyguardManager.isKeyguardLocked`; `unlock()` answers true only when not
  locked. Part 2 replaces the binding with one that asks with `requestDismissKeyguard` and item 23's app lock.
- `val presets: List<Int>` = `R.string.call_reply_1` to `call_reply_4` (in `:core:data`, "Words").
- `fun reply(chat: ChatId, generation: Long, text: String): Job`, launched in `@ApplicationScope` so the ringing
  screen closing does not cancel it. Blank does nothing. If `locked`, `unlock()` first, and false sends nothing.
  Then, while that generation is still ringing, `decline()` and wait (at most 10 seconds) for its end: the text is
  sent with `ComposerRepository.send(chat, text, null, null)` only on outcome `Declined`; any other end, or no end in
  time, sends nothing (spec "A decline that fails"). If that generation has already stopped ringing (the owner was
  typing in "Write your own"), it only sends the text.
- A failed send is spec 018's and item 16's `FailedSends`' (AC-12).

### Calls that ring on the phone only (`PhoneOnlyCalls.kt`)

- Collects `bridge.phoneOnly` (never `callUpdates`, so a phone-only call never rings here); keeps the live ones by
  generation; `val notices: StateFlow<List<PhoneOnlyNotice>>` with `PhoneOnlyNotice(generation, chat, who: CallWho,
  group: Boolean, video: Boolean)`. A notice goes when its call's update is no longer live, 120 seconds after it
  arrived (the core's `RING_LIMIT`; the core drops calls past four with no event), on unlink and when the core stops.
  A call that ends `Missed` while the core was connected is handed to `MissedCalls` as live.
- **`CallRinging.kt`** (in `:service`, part 2 starts it): sends `SetCallRinging(rings)` when the core starts, when
  ZapFast comes to the front, and on `NotificationManager.ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED` and
  `ACTION_APP_BLOCK_STATE_CHANGED`. `rings` is true when notifications are on for ZapFast and the `incoming_calls`
  channel is missing or its importance is not `IMPORTANCE_NONE` (part 2 creates the channels before starting it).

### The Calls list (`CallLogRepository.kt`, `CallDeletions.kt`, `CallTimes.kt`)

- **`val rows: StateFlow<List<CallRow>?>`:** `null` until the first answer. Sends `LoadCallLog` when the core
  reaches `Running` and no answer has come, and again after any `ConversationEvent` that adds a message with call
  content, removes a message, clears a chat or removes a chat, throttled to one request per 500 ms with the trailing
  request kept. It runs from construction, with or without a collector (the badge needs it). The core's answer is
  filtered: no entry of a locked chat (`KnownChat.locked`), none matched by a deletion.
- **`CallRow(entry: CallEntry, who: CallWho, icon: CallIcon, missed: Boolean)`**, with `CallIcon { Received, Made,
  Missed }`:

  | Direction | Outcome | Icon | `missed` |
  |---|---|---|---|
  | incoming | `Missed`, `NoAnswer` | `Missed` | yes |
  | incoming | `Answered`, `Declined`, `AnsweredElsewhere`, `DeclinedElsewhere`, `Busy`, `Failed`, `ConnectionLost` | `Received` | no |
  | placed | any | `Made` | no |

- **Deletions:** `CallDeletions` keeps `(chat, incoming, timeMs)` triples in `call_deletions.pb` (a DataStore with a
  hand-written serializer: a count, then each triple; a corrupt file reads as empty). An entry is deleted when one
  triple has its chat and direction and a time within 120 s of its own. `delete(entry)` adds one; the newest 1,000
  are kept; `clear()` on unlink. Ids are never stored.
- **`CallTimes.kt`:** `callTime(timeMs, nowMs, zone): CallTime` (`Today(h, m)`, `Yesterday(h, m)`, `ThisWeek(day:
  DayOfWeek, h, m)` for two to six days ago, `ThisYear(date: LocalDate, h, m)`, `Earlier(date: LocalDate, h, m)`) and
  `callLength(seconds): CallLength` (`Seconds(n)` under 60, `Minutes(n)` rounded down under 3,600, `Hours(h, m)`);
  part 2 words them in the phone's 12- or 24-hour setting.

### Missed calls and the badge (`MissedCalls.kt`, `CallsSeen.kt`)

- **Live missed calls:** a session that ends `Missed` after ringing here, or a phone-only call that ends `Missed` while
  connected, adds to its chat's `MissedNotice(chat, who: CallWho, count, lastMs, video, group)`. A locked chat's
  (`who.locked`) has no actions; a group's has Message only (plan question 6). `fun callsOpened()` removes all;
  `VisibleChat` being that chat, `fun calledBack(chat)`, a call with that chat answered or placed, and unlink remove
  one.
- **The badge:** `CallsSeen` keeps `openedMs` and `linkedMs` in `calls_seen.pb` (two longs; corrupt reads as zero).
  `val badge: StateFlow<Int>` counts the rows with `missed` and `timeMs` after both; `callsOpened()` sets `openedMs`
  to now. Part 2 shows "99+" over 99.

### Unlink and link (`CallsLifecycle.kt`)

`CallsLifecycle(bridge, deletions, seen, missed, phoneOnly)` watches `bridge.state`'s link status: on a change to
`Unlinked` or `LoggedOut` it clears the deletions, the missed notices and the phone-only notices; on a change to
`Linked` it sets `CallsSeen.linkedMs` to now. Part 2 starts it with the others.

### Routes (`CallRoutes.kt`) and echo flags (`media/call/EchoRule.kt`)

- `fun routeControl(available: List<CallRoute>): RouteControl` is `Toggle` when the routes are exactly an earpiece
  and a speaker, `None` when there is one route or none, else `Sheet`. A blank Bluetooth name is `null`, which part 2
  words "Bluetooth".
- `class EchoRule(overrides: EchoOverrides)` with `fun effects(route: CallRoute?, platform: PlatformEffects):
  Effects`: `phoneEcho` is `platform.echo`, unless `overrides` holds this phone (`Build.MANUFACTURER`, `Build.MODEL`)
  with the route's kind, which forces it false; `phoneNoise` and `phoneGain` are `platform.noise` and
  `platform.gain`. A `null` route counts as `Earpiece`. `EchoOverrides` is a list of `(manufacturer, model,
  RouteKind)`, empty until AC-21's run finds the other side hears echo on a phone and route.

### Shared with item 14

- **`ProximityLock`** (`media/voice/`): `acquire()` takes a `PROXIMITY_SCREEN_OFF_WAKE_LOCK` once; `release()` lets it
  go with `RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY`. `EarpieceRouter` uses it, unchanged in behaviour. Whichever of items
  14 and 25 is built first writes it; the other uses it.
- **`AppSound`:** `SoundOwner.Call` and `fun release(owner)` (does nothing unless `owner` holds the sound). On a
  `Call` claim the player pauses and the recorder pauses as `Interrupted` (item 14's AC-14), in place of item 14's
  stop for other owners; while the owner is `Call`, `play` returns false and `start` returns `null`. The call
  releases the sound when its session ends.

### The audio engine (`CallAudioEngine.kt`, `AudioIo.kt`, `Loudness.kt`)

`class CallAudioEngine(port: CallAudioPort, rule: EchoRule, io: AudioIo)` with `fun start(route:
StateFlow<CallRoute?>): Boolean`, `fun stop()`, `fun setHeld(held: Boolean)` and `val level: StateFlow<Float>`.
`AudioIo` wraps `AudioRecord`, `AudioTrack` and the effects so tests use a fake.

- **Capture thread** (`THREAD_PRIORITY_URGENT_AUDIO`): `AudioRecord(VOICE_COMMUNICATION, 16_000, CHANNEL_IN_MONO,
  ENCODING_PCM_16BIT)` with a buffer of the larger of four frames and `getMinBufferSize`; reads one frame at a time
  into `port.pushMic`. On the `AudioRecord`'s audio session id it attaches `AcousticEchoCanceler`, `NoiseSuppressor`
  and `AutomaticGainControl` where `isAvailable()`, enabled, and reports them as `PlatformEffects`.
- **Playback thread** (`THREAD_PRIORITY_URGENT_AUDIO`): `AudioTrack` with `USAGE_VOICE_COMMUNICATION`,
  `CONTENT_TYPE_SPEECH`, 16 kHz mono PCM 16-bit, `PERFORMANCE_MODE_LOW_LATENCY`, a buffer of three frames; each loop
  writes `port.pullSpeaker()` (blocking write), then, while `Effects.phoneEcho` is false, `port.played(frame,
  delayMs)`, where `delayMs` is the samples written minus `AudioTimestamp.framePosition`, divided by 16 (samples per
  ms at 16 kHz); 0 when `getTimestamp` returns false. Held, it still pulls and writes zeros.
- **Start and failure:** `start` answers false, and starts nothing, if either `AudioRecord` or `AudioTrack` does not
  reach its initialised state; the service then ends the call (plan question 7).
- **Effects:** on start and on each route change, `port.setEffects(rule.effects(route.value, platform))`.
- **Loudness:** each played frame's RMS (samples over 32768, 0 to 1) through a follower (each frame moves the level
  `1 − e^(−60/60)` of the way up when louder, `1 − e^(−60/300)` down when quieter) into `level`; part 2 scales the
  hero by `1 + 0.06 × level`.
- Nothing is recorded or kept: frames live only in the two loops' buffers.
- The audio mode is Telecom's (it sets communication mode for a self-managed call); the engine does not set it.

### Telecom and the service (`TelecomCalls.kt`, `CallService.kt`, `ServiceCallIntents.kt`)

- **`TelecomCalls(context, calls: CallRepository)`:** `CallsManager.registerAppWithTelecom(CAPABILITY_BASELINE)` once
  (part 2 calls it). For each session it calls `addCall(CallAttributesCompat(displayName = name or "Locked chat",
  address = Uri.fromParts("zapfast", "call", null), direction, CALL_TYPE_AUDIO_CALL, SUPPORTS_SET_INACTIVE))`; the
  number never goes to Telecom. Callbacks: `onAnswer` → `calls.answer()` (marking the call answered by Telecom),
  `onDisconnect` → `decline()` while ringing else `end()`, `onSetInactive` → `calls.hold()`, `onSetActive` →
  `calls.resume()`. Inside the scope: an incoming call answered in ZapFast (not by Telecom) calls
  `answer(CALL_TYPE_AUDIO_CALL)` when the phase reaches `Accepted`; a placed call calls `setActive()` when the phase
  reaches `Active`. The session's end calls `disconnect`:

  | End | `DisconnectCause` |
  |---|---|
  | the owner ended or cancelled it, or declined it here | `LOCAL` (`REJECTED` for a decline) |
  | `Answered` ended by the other side, `Declined` by the other side | `REMOTE` |
  | incoming `Missed`, `NoAnswer` | `MISSED` |
  | `Busy` | `BUSY` |
  | `AnsweredElsewhere` | `ANSWERED_ELSEWHERE` |
  | `DeclinedElsewhere` | `REJECTED` |
  | placed `NoAnswer` | `REMOTE` |
  | `Failed`, `ConnectionLost` | `ERROR` |

  "The owner ended it" is known from `end()` and `decline()`; otherwise the other side ended it. It maps
  `CallEndpointCompat` to `CallRoute` (`TYPE_EARPIECE`, `TYPE_SPEAKER`, `TYPE_BLUETOOTH`, `TYPE_WIRED_HEADSET`;
  `TYPE_STREAMING` as `Speaker`, `TYPE_UNKNOWN` as `Earpiece`) and exposes `currentRoute`, `availableRoutes` and
  `requestRoute(route)`.
- **`CallService`** (a plain `Service` with its own `CoroutineScope`, as `ConnectionService`, `@AndroidEntryPoint`):
  one notification id, `CALL_NOTIFICATION_ID = 7001`. An incoming session: `startForeground(ringing,
  FOREGROUND_SERVICE_TYPE_PHONE_CALL)`; at answer, `startForeground(ongoing, FOREGROUND_SERVICE_TYPE_PHONE_CALL or
  FOREGROUND_SERVICE_TYPE_MICROPHONE)` (a bitwise or) and `engine.start`. A placed session: `startForeground(ongoing,
  PHONE_CALL or MICROPHONE)` and `engine.start` at `Placing`. It re-posts the ongoing notification on each session
  change (timer, "Calling…", "On hold"), calls `engine.setHeld(session.held)`, holds `ProximityLock` while the route
  is the earpiece and the call is answered, ends the call when `engine.start` answers false, and stops itself and the
  engine when the session is `null`.
- **Starting it** (`CallService.start(context, session)`): `startForegroundService`; when that throws
  `ForegroundServiceStartNotAllowedException` for an incoming call, `CallPoster` posts the ringing notification
  itself with the same id, and the service starts at Answer, which comes from that notification's action.
- **`ServiceCallIntents`** implements `CallIntents` in part 1: answer, decline and hang up as `CallService` actions;
  `callBack(chat)` as a `CallService` action that places the call; `message(chat)` with item 16's open-a-chat extras;
  `openCalls()` and `openLockedChats()` as `MainActivity` launches with a `destination` extra (`calls`,
  `locked_chats`) that part 2 reads; `ringing(generation)` and `openCall()` open `MainActivity` until part 2 points
  them at `IncomingCallActivity` and the call screen.

### Notifications (`CallChannels.kt`, `CallNotifications.kt`, `CallIntents.kt`, `CallPoster.kt`)

- **Channels** (`CallChannels.create()`, called in part 2): `incoming_calls` ("Incoming calls", `IMPORTANCE_HIGH`,
  the default ringtone with `USAGE_NOTIFICATION_RINGTONE`, vibration, public on the lock screen); `ongoing_calls`
  ("Ongoing calls", `IMPORTANCE_LOW`, no sound, no badge); `missed_calls` ("Missed calls", `IMPORTANCE_DEFAULT`,
  badge on).
- **`CallIntents`** (interface): `fun ringing(generation: Long): PendingIntent`, `answer(): PendingIntent`,
  `decline(): PendingIntent`, `hangUp(): PendingIntent`, `openCall(): PendingIntent`, `callBack(chat: ChatId):
  PendingIntent`, `message(chat: ChatId): PendingIntent`, `openCalls(): PendingIntent`, `openLockedChats():
  PendingIntent`.
- **Builds** (`CallNotifications`): `ringing(session)`: `CallStyle.forIncomingCall(person, decline, answer)`,
  `setFullScreenIntent(ringing, true)`, category `CALL`, ongoing, on `incoming_calls`. `ongoing(session)`:
  `CallStyle.forOngoingCall(person, hangUp)`, on `ongoing_calls`; its text is "Calling…" before the call is answered,
  "On hold" while held, else "Ongoing voice call" with the chronometer from `activeSinceMs`. `phoneOnly(notice)`: on
  `ongoing_calls`, silent, no actions, the phone-only text for its kind (`call_phone_only_voice`,
  `call_phone_only_video`, `call_phone_only_group_voice`, `call_phone_only_group_video`). `missed(notice)`: on
  `missed_calls`, "Missed voice call", "Missed video call" or the count, `setWhen(lastMs)`, actions Call back and
  Message (Message only for a group), tap `openCalls()`; locked: "Missed call", "Locked chat", no actions, tap
  `openLockedChats()`. The `Person` is the name and photo, or "Locked chat" with the `lock` icon.
- **`CallPoster`** (`@Singleton`; part 2 starts it): posts and cancels with `NotificationManagerCompat`, after
  checking that notifications are on, outside item 16's poster, its 40-chat cap and its summary. Phone-only notices:
  tag `call_phone_only`, id = the generation's low 31 bits; posted when a notice appears, cancelled when it goes.
  Missed notices: tag `call_missed:` plus the chat id, id 7003; posted on each change, cancelled when one goes. The
  ringing fallback above: id 7001, no tag.

### Words

In `:core:notifications`' `strings.xml`: `call_channel_incoming`, `call_channel_ongoing`, `call_channel_missed`,
`call_incoming_voice` ("Incoming voice call"), `call_ongoing_voice` ("Ongoing voice call"), `call_calling`
("Calling…"), `call_on_hold` ("On hold"), `call_hang_up`, `call_answer`, `call_decline`, the four `call_phone_only_*`
texts (the spec's words), `call_missed_voice`, `call_missed_video`, `call_missed_count` (a plural, "%d missed calls"),
`call_missed_locked` ("Missed call"), `call_locked_chat` ("Locked chat"), `call_back` ("Call back"), `call_message`
("Message"). In `:core:data`'s: `call_reply_1` to `call_reply_4` (the spec's four quick replies). The screens' words
come with part 2, in `:feature:calls`.

### Logging

`CallRepository`, `PhoneOnlyCalls`, `QuickReplies` and `CallService` each log one line per action through the app's
logger (`ZapLog`, as item 16 does) with the kind, the phase or outcome and nothing else ("call: placed", "call: phase
Ringing", "call: ended NoAnswer", "call: phone only", "call: refused Blocked", "call: hold", "call: quick reply
sent"); no generation, id, chat, name, number, text or audio (F-SEC-8, AC-28).

### Order of work

For the owner's Claude Code session, at the time "When" gives.

1. **Fork pull request 1** (the audio seam), from the owner's computer; it can go in at any time.
2. **Fork pull request 2** (phone-only calls and refusals), rebased on the fork changes merged before it.
3. **`feature/calls-bridge`:** the submodule move, "Bridge contract" with its tests, `model/`, `CoreBridge`,
   `CallAudioPort`, `RealCoreBridge`, the fakes and their tests. Checks: the core build and the Rust checks; then
   `:core:model`, `:core:bridge` and `:core:testing`; then everything.
4. **`feature/calls-data`:** `data/calls/` with its tests; the item 14 edits ("Shared with item 14"); the engine and
   `EchoRule`; the notifications, the poster and the strings; `TelecomCalls`, `CallService`, `CallRinging` and
   `ServiceCallIntents`; the system reviews; the "Document edits". Still nothing registered, started or posted.
5. **Part 2:** written at the time "When" gives, agreed, then built.

### Risks

- **The seam is new code in the fork's call engine:** its tests pin frames both ways, the queues never waiting, mute,
  the canceller's reference, the effect flags and that no device opens; the desktop's own tests run unchanged.
  Riskiest step: 1.
- **Starting the call service from the background:** Android may refuse a foreground service started while ringing
  with ZapFast in the background. `CallPoster` then posts the ringing notification, and the service starts at Answer,
  which is a tap on a notification or a screen; part 2's hands-on run checks both on both phones.
- **A call notification with no service:** Android 14 and later may refuse a `CallStyle` notification from an app
  with no foreground service and no full-screen permission. `CallPoster` then posts the same notification without
  `CallStyle`, with Answer and Decline actions; part 2's hands-on run with full-screen off checks it.
- **The microphone in the background on Android 14:** the answer tap is the user's own act, which Android counts for
  the microphone type; part 2's hands-on run answers from the notification with ZapFast in the background (spec
  "Permissions").
- **Bluetooth names:** unverified whether Telecom gives endpoint names without the nearby-devices permission; where a
  phone gives none, the sheet says "Bluetooth" (`CallRoute.name` null).
- **Answering over a mobile call** may end the mobile call on one of the phones; part 2's AC-9 run on both phones
  fills `MobileCallWarning` (part 2's per-phone table of when to show "Answering ends your mobile call").
- **Echo:** the rule turns the core's canceller off where the phone's is attached; AC-21's run adds an
  `EchoOverrides` row where the other side hears echo.
- **Fork pull request 2's order:** it touches the files items 13 to 24's fork changes touch; it is rebased on theirs,
  and its tests run after the rebase.

### Proof

These are the criteria part 1 can show. AC-1, AC-7, AC-8, AC-10, AC-17, AC-20, AC-22, AC-27 and AC-29, and the
hands-on part of the rest, come with part 2. Tests that wait use `TestScope`'s virtual time and a fixed `Clock`.

| Criterion | Shown by |
|---|---|
| AC-2 (data) | `CallRepositoryTest`: each phase to its session; each outcome to its end and the 2-second end display; end before `Dialing` sends `CancelCall` then `HangupCall` and clears at once, later updates ignored; unlink hangs up and clears at once; the core stopping mid-call; the 15-second stuck-`Placing` end |
| AC-3 (data) | `CallRepositoryTest.placeChecks` (not a person by id, own id, call up, not connected, blocked, placed); `twoTapsPlaceOne`; `refusalsClearAndReport` (each of the five) |
| AC-4 (data) | `CallNotesTest` (each note, newest wins, the one still standing returns, only while active, no `Muted` while held) |
| AC-5 | `CallRepositoryTest.muteFollowsTheCore` |
| AC-6 (data) | `CallRoutesTest` (toggle, none, sheet, blank names); `TelecomCallsTest.endpointsMap`; `AppSoundTest.callPausesPlaybackAndRecording`, `releaseOnlyByTheOwner`; `VoicePlayerTest.noPlayDuringACall`; `VoiceRecorderTest.noStartDuringACall`; `ProximityLockTest`; item 14's `EarpieceRouterTest`, unchanged |
| AC-9 (data) | `CallHoldTest` (mute kept and restored, mute changed while held, hold cleared with the call); `CallServiceTest.heldPlaysSilence` |
| AC-11 (data) | `CallRepositoryTest.answerOnce`, `firstOfAnswerAndDeclineWins`, `callBackReplacesTheEnd`; `TelecomCallsTest` (callbacks, `answer` once, no loop, every disconnect cause) |
| AC-12 (data) | `QuickRepliesTest`: unlocked, locked, unlock refused, blank, sent only on `Declined`, nothing on a failed decline or none in 10 seconds, sent alone after the call stopped, not cancelled with the caller |
| AC-13 (data) | `CallRepositoryTest.unansweredIncomingGoesAtOnce`, `elsewhereWordsOnlyWithTheScreen` |
| AC-14, AC-15 (data) | `PhoneOnlyCallsTest` (notice per call, gone at its end, after 120 seconds, on unlink and stop; missed handed on; the live call unchanged); `CallRingingTest` (each trigger, missing channel); the fork tests of pull request 2 |
| AC-16 (data) | `CallRepositoryTest.lockedChatHasNoName`; `CallLogRepositoryTest.lockedLeftOut`; `MissedCallsTest.lockedHasNoActions`, `lockedNotCounted` |
| AC-18 (data) | `CallLogRepositoryTest` (first load at `Running`, reload on each trigger, throttled with the trailing request kept, with no collector, the icon table); `CallTimesTest` (each span, lengths 45 s, 12 min 40 s, 65 min) |
| AC-19 (data) | `CallDeletionsTest` (match by chat, direction and 120 s; the primary phone's copy stays deleted; kept across restart; corrupt file; cleared on unlink); `CallsLifecycleTest` |
| AC-21 (data) | `EchoRuleTest` (each flag, an override, a null route); `CallAudioEngineTest` with a fake `AudioIo` (frames both ways, held writes zeros, `played` only while `phoneEcho` is false, the delay with and without a timestamp, effects on a route change, `start` false on a failed init); `LoudnessTest` |
| AC-23 (data) | `MissedCallsTest` (live only, one per chat with the count, each removal, a group's Message only); `CallNotificationsTest` (Robolectric: channels, styles, texts, actions, the locked build); `CallPosterTest` (tags, ids, post and cancel, the ringing fallback, the plain fallback) |
| AC-24 | `MissedCallsTest.badge` (after opening and linking, cleared by opening, deleted not counted) |
| AC-25 | the bridge tests |
| AC-26 | the fork tests of both pull requests |
| AC-28 | `CallsLoggingTest` in `:core:model` (`toString`s); `debug_hides_call_ids_and_chats`; `scrubber_masks_call_ids` |
| (service) | `CallServiceTest` (Robolectric `ServiceController`: foreground types for each direction, the ongoing text, the engine started at answer or at `Placing`, a failed engine ends the call, stopped when the session is `null`) |

Commands: the core build and the Rust checks; then, module by module, compile, detekt and unit tests for
`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`, `:core:media`, `:core:notifications` and `:service`;
then `spotlessCheck detekt lint test verifyRoborazziDebug`.

Hands-on: none in part 1; part 2 holds AC-27's runs.

### Part 2: the screens

**Status of part 2:** Agreed (owner, 2026-12-25; the owner asked for every open suggestion to be taken).

**EGM review of part 2:** plan 2026-12-25: 5 blocker, 82 major, 65 nit; 151 fixed, 0 contested, 0 escalated, 1
declined; re-check 2026-12-25: 0 blocker, 11 major, 16 nit; 27 fixed, 0 contested, 0 escalated, 0 declined.

**Branch:** `feature/calls-screens`, from `main`, once part 1 is built and merged (`feature/calls-bridge`, `feature/calls-data`) and the part 2s of items 15, 16, 17,
18, 21 and 23 are built and merged.

- **Checked against** `main` at `ea4f0c8` (the overhaul merged in PR 130; item 11 built; item 13's bridge merged in
  PR 140) and the core at `f3e6f0b`. Part 1 is agreed and not built, so this part names its pieces as its text above
  does.
- **The other items' part 2s:** the plans of items 16 to 20 are merged (PRs 142 to 147) and not built; items 21's and
  23's are open drafts (PR 148, PR 150); item 15's and item 14's are not written yet.
- **Names used from them:** item 15's `LinkRouter`, `LinkOpen`, `onNewIntent` and `MergedManifestTest`; item 16's
  `NotificationsStarter`, `startsNotifications`, `openNotification`, `AnnounceSheet`, `AnnounceAskStore`,
  `OfficialApp`, `NotificationSettings`; item 17's chat list `SnackbarHost`; item 18's conversation overflow; item
  21's `ContactInfoKey`, `InfoExits`, `ZapActionGroup`, the New chat route and `NewChatExits`, `Avatars`,
  `LocalAvatars`, `AvatarsFromRepository`, `AvatarRequests`; item 23's `AppLock`, `Authenticator`, `PromptHost`,
  `BiometricAuthenticator`, `NewChatMode`, the Privacy screen, `PrivacyKind.Calls` and `ChoiceRoute`.
- **Before building,** this part is checked against each of those as built, and any name that moved is corrected
  here first (part 2 question 8). What each screen does stays the same.

Folders:

| Short | Folder |
|---|---|
| `calls/` | `android/feature/calls/src/main/kotlin/com/xenostar/zapfast/feature/calls/` |
| `chats/` | `android/feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/` |
| `info/` | `android/feature/chatinfo/src/main/kotlin/com/xenostar/zapfast/feature/chatinfo/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `settings/` | `android/feature/settings/src/main/kotlin/com/xenostar/zapfast/feature/settings/` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `shell/` | `android/app/src/main/kotlin/com/xenostar/zapfast/shell/` |
| `app/` | `android/app/src/main/kotlin/com/xenostar/zapfast/` |
| `data/`, `model/`, `media/`, `notify/`, `service/`, `testing/` | as in part 1 ("Files that change") |

Paths that start with `android/` or `docs/` are from the repository root; the rest use the short folders. A test
named `calls/…/NameTest.kt` is in the same module's `src/test/kotlin/`, same package path, on Robolectric, as
`ChatsScreenTest` is; its screenshots are in that module's `src/test/snapshots/`.

**Words of this part:** *the call window* is `CallActivity`, which holds the ringing screen and the call screen; *the
starter* is the shell's call starter; *the bar* is the "Return to call" bar.

#### What is on `main` today

| Place | Today | What this part needs |
|---|---|---|
| `app/MainActivity.kt` (38-126) | A `ComponentActivity`; `enableEdgeToEdge()`; picture in picture; `setContent { ZapTheme { OnboardingHost(…, main = { ShowOnline(); MainShell() }) } }`; no `onNewIntent`; default `launchMode`; KDoc "The single activity (PRD D-25)" | Item 15's part 2 adds `onNewIntent` and the route, item 23's the cover, item 21's `LocalAvatars`; this part changes the KDoc |
| `android/app/src/main/AndroidManifest.xml` | One activity, `.MainActivity`, `configChanges="screenSize|smallestScreenSize|screenLayout|orientation"`; one permission | Nothing ("The manifests") |
| `android/service/src/main/AndroidManifest.xml` | `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_REMOTE_MESSAGING`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `ACCESS_NETWORK_STATE`; `ConnectionService` | The call permissions and `CallService` |
| `app/ZapFastApplication.kt` (24-27) | `foreground.observe()` (item 16's part 2 adds `NotificationsStarter.start()`) | `CallsStarter.start()` after it |
| `shell/MainShell.kt` | `MainShellViewModel` with an empty `@Inject constructor()` (105-108), built by hand in `SamplePages.kt` 78, `MainShellTest` and `ChatsReturnTest`; `CallsKey` draws `PlaceholderDestination(nav_calls, ZapIcons.Call, placeholder_calls)` (268-274); `ZapNavItem(ZapIcons.Call, nav_calls)` with no badge (211); slots with defaults, as `pictureInPictureClosed` (201) | The Calls tab, the badge, the bar, the starter, a `SnackbarHost` |
| `ZapNavItem` (`ds/component/ZapNavBar.kt` 54) | `badge: String? = null`, drawn as an `error` `Badge` | Used as it is |
| `conv/TopBar.kt` (53-168) | Back, avatar, title and status (item 18's part 2 adds the overflow) | The call button before the overflow |
| `conv/ConversationUiState.kt` (46) | `group: Boolean` | `callable: Boolean` |
| `:feature:calls` | Only `build.gradle.kts` (`core:designsystem`, `core:model`, `core:data`), no Hilt plugin | The call window, its screens, the Calls tab |
| `ds/` | `FloatingOngoingCard`, `ZapButtonGroup`, `ZapTonalIconButton`, `ZapButton` (`ZapButtonStyle`), `ZapSheet`, `EmptyState(icon, title, body)`, `ZapLargeTitleBar(title, state)`, `ZapHero(shape, color, content)`, `ShapeAvatar`, `HeroShape`, `rememberZapRotation`, `rememberZapBreathing`, `ZapTheme.state.reduceMotion`, `zapSpatial`, `zapEffects`, `TextStyle.tabular()`, `ZapHaptic.Confirm`, `ToggleOn`, `ToggleOff`; no Medium FAB, no call controls | `ZapMediumFab`, `ZapCallControls`, `ZapReturnBar`, `rememberMicRequest` |
| Icons (`android/core/designsystem/tools/fetch-assets.mjs` 18) | `call`, `call_end`, `mic`, `mic_off`, `volume_up`, `keyboard_arrow_down`, `lock`, `call_received`, `call_made`, `call_missed`, `add_call`, `edit`, `bolt`, `bluetooth_audio`, `send`, `arrow_back` are vendored; the count check at 46 | `headphones` added (part 2 question 7) |
| Microphone | No `RECORD_AUDIO` on `main`; item 14's part 1 puts `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS` and `WAKE_LOCK` in `android/core/media/src/main/AndroidManifest.xml` | The request ("The microphone") |

#### Additions to part 1

Pieces this part needs that part 1 did not name, or names it changes. They go in `feature/calls-screens` with their
tests.

- **`data/calls/CallWindow.kt`:** `object CallWindow { const val CLASS =
  "com.xenostar.zapfast.feature.calls.window.CallActivity"; const val ACTION_RING = "com.xenostar.zapfast.call.RING";
  const val ACTION_OPEN = "com.xenostar.zapfast.call.OPEN"; const val ACTION_ANSWER =
  "com.xenostar.zapfast.call.ANSWER"; fun intent(context: Context, action: String): Intent =
  Intent(action).setClassName(context.packageName, CLASS) }`. `:service` and the shell reach the call window through
  it, since neither may depend on `:feature:calls` (TRD §6.2 rule 1). `calls/window/CallWindowNameTest.kt` checks
  `CallWindow.CLASS == CallActivity::class.java.name`.
- **`data/calls/CallAudioState.kt`:** `interface CallAudioState { val route: StateFlow<CallRoute?>; val routes:
  StateFlow<List<CallRoute>>; val level: StateFlow<Float>; fun request(route: CallRoute) }`, so the screens read
  routes and loudness without depending on `:service` or `:core:media`. `service/calls/TelecomCallAudio.kt`
  (`@Inject constructor(telecom: TelecomCalls, engine: CallAudioEngine)`) passes `currentRoute`, `availableRoutes`,
  `requestRoute` and `engine.level` through, bound in `CallsServiceModule`. With no call up, `route` is null, `routes`
  empty and `level` 0. `level` is 0 to 1 (part 1's loudness), clamped.
- **`data/calls/Callable.kt`:** `fun callable(chat: ChatId, ownIds: Set<String>): Boolean`, the first check of `place`
  (a person by id and not the owner), so the buttons show exactly where `place` would not answer `NoButton`. `place`
  calls it.
- **`data/calls/CallNotices.kt`:** `@Singleton class CallNotices @Inject constructor(calls: CallRepository,
  @ApplicationScope scope: CoroutineScope)`, collecting `placeErrors` from construction into `val notice:
  StateFlow<PlaceResult?>`, with `fun take()`. It outlives `MainActivity`, so a refusal that arrives while only the
  call window is open is kept until ZapFast shows it.
- **`data/calls/FullScreenAccess.kt`:** `interface FullScreenAccess { fun allowed(): Boolean; fun openSettings(context:
  Context) }` and `AndroidFullScreenAccess`: `allowed()` is `NotificationManager.canUseFullScreenIntent()` on API 34
  and later, true before; `openSettings` starts, on API 34 and later, `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`
  with `package:` ZapFast and, before 34 or on `ActivityNotFoundException`, `Settings.ACTION_APP_NOTIFICATION_SETTINGS` with `EXTRA_APP_PACKAGE`.
- **`data/calls/MobileCall.kt`:** `interface MobileCall { val inMobileCall: StateFlow<Boolean> }` and
  `AudioManagerMobileCall` (`@Singleton`): true while `AudioManager.mode == MODE_IN_CALL`, read at construction and on
  each `OnModeChangedListener` call (API 31 and later, the app's minimum), registered once for the process (part 2
  question 5).
- **`data/calls/MobileCallWarning.kt`:** `object MobileCallWarning { fun shows(manufacturer: String, model: String,
  inMobileCall: Boolean): Boolean }` over a list of `(manufacturer, model)` rows, matched case-insensitively against
  `Build.MANUFACTURER` and `Build.MODEL`, where answering ends a mobile call; empty until AC-9's run fills it;
  `inMobileCall` false answers false.
- **`data/calls/ActivityUnlockGate.kt`:** the full `UnlockGate` ("The unlock"), bound in `CallsModule` in place of
  `KeyguardUnlockGate`, which stays as its keyguard check.
- **`data/calls/QuickReplies.kt`** (part 1): `reply(chat, generation, text)` returns `Deferred<Boolean>` in place of
  `Job`: true once the unlock passed or was not needed, false when it was refused; the send goes on in
  `@ApplicationScope` as part 1 says. The screen needs the answer to know whether to close.
- **`data/calls/CallsModule.kt`** (part 1): binds `ActivityUnlockGate`, `CallNotices`, `AndroidFullScreenAccess`,
  `AudioManagerMobileCall`.
- **`service/calls/TelecomCalls.kt`** and **`CallsLifecycle.kt`** (part 1): `TelecomCalls.register()` (calls
  `registerAppWithTelecom` once and starts its session collector) and `CallsLifecycle.start()` are the names this part
  calls.
- **`service/calls/ServiceCallIntents.kt`** (part 1): pointed at the new screens ("Ways in"); the `destination` extra
  part 1 gave `openCalls()` and `openLockedChats()` is dropped for item 16's `zapfast-notify` addresses.

#### Files that change

| File | Change |
|---|---|
| `calls/window/CallActivity.kt` | new: the call window |
| `calls/window/CallHost.kt` | new: `CallHost(pendingAnswer, onLeave, onFinish)`, which picks the ringing screen or the call screen |
| `calls/call/CallViewModel.kt`, `CallScreen.kt`, `CallUi.kt`, `CallWords.kt`, `AudioSheet.kt` | new: the call screen and the Audio sheet |
| `calls/ringing/RingingViewModel.kt`, `RingingScreen.kt`, `RingingUi.kt` | new: the ringing screen |
| `calls/list/CallsRoute.kt`, `CallsViewModel.kt`, `CallsScreen.kt`, `CallsUi.kt`, `CallsExits.kt`, `CallRowText.kt` | new: the Calls tab |
| `calls/CallPhoto.kt` | new: `CallPhoto(who: CallWho, size: Dp)`, the hero's photo ("The call screen") |
| `android/feature/calls/build.gradle.kts` | edited: the Hilt and KSP plugins; `androidx.activity.compose`, `androidx.fragment`, `hilt.lifecycle.viewmodel.compose`, `lifecycle.runtime.compose`, `kotlinx.coroutines.android`; `testImplementation(project(":core:testing"))` and the test libraries as `:feature:chats` has |
| `android/gradle/libs.versions.toml` | edited: `androidx-fragment = "androidx.fragment:fragment-ktx"`, the newest stable at build time, unless item 23 added it |
| `android/feature/calls/src/main/AndroidManifest.xml` | new: `CallActivity` |
| `android/feature/calls/src/main/res/values/strings.xml` | new: "Words" |
| `ds/expressive/CallControls.kt` | new: `ZapCallControls` and `RouteButton` |
| `ds/expressive/MediumFab.kt` | new: `ZapMediumFab` |
| `ds/component/ReturnBar.kt` | new: `ZapReturnBar` |
| `ds/component/MicRequest.kt` | new: `rememberMicRequest`, if item 14's part 2 has not added it ("The microphone") |
| `android/core/designsystem/build.gradle.kts` | edited: `implementation(libs.androidx.activity.compose)`, if not there |
| `android/core/designsystem/tools/fetch-assets.mjs` | edited: `headphones` in `ICONS`; the count check one more than on `main` at build time |
| `ds/generated/ZapIcons.kt`, `android/core/designsystem/src/main/res/drawable/zap_ic_headphones.xml`, `zap_ic_headphones_filled.xml`, `android/core/designsystem/third_party/SOURCES.md` | regenerated by the script |
| `android/core/designsystem/src/test/kotlin/com/xenostar/zapfast/core/designsystem/icons/IconsTest.kt` | edited: the count, one more |
| `data/calls/CallWindow.kt`, `CallAudioState.kt`, `Callable.kt`, `CallNotices.kt`, `FullScreenAccess.kt`, `MobileCall.kt`, `MobileCallWarning.kt`, `ActivityUnlockGate.kt` | new: "Additions to part 1" |
| `data/calls/CallsModule.kt`, `CallRepository.kt`, `QuickReplies.kt` (part 1) | edited: "Additions to part 1" |
| `data/notify/CallAppAskStore.kt` | new: the which-app sheet's flag |
| `data/DataModule.kt` | edited: binds `CallAppAskStore` |
| `data/security/BiometricAuthenticator.kt` (item 23) | edited: more than one attached activity ("The unlock") |
| `model/Links.kt` (item 15) | edited: `LinkOpen.ShowCalls` |
| `data/link/LinkRouter.kt` (item 15, item 16's `openNotification`) | edited: `open/calls` sets `ShowCalls` |
| `testing/FakeCallRepository.kt`, `FakeCallLogRepository.kt`, `FakeCallAudioState.kt`, `FakeUnlockGate.kt`, `FakeCallAppAskStore.kt`, `FakeFullScreenAccess.kt`, `FakeMobileCall.kt`, `FakeCallNotices.kt`, `FakeQuickReplies.kt` | new |
| `testing/FakeLinkRouter.kt` (item 15) | edited: `ShowCalls` |
| `service/calls/TelecomCallAudio.kt`, `CallsStarter.kt` | new |
| `service/calls/CallsServiceModule.kt`, `ServiceCallIntents.kt`, `TelecomCalls.kt`, `CallsLifecycle.kt` (part 1) | edited: "Additions to part 1", "Ways in" |
| `notify/CallIntents.kt`, `notify/CallNotifications.kt` (part 1) | edited: `answerInWindow()`, `ringing()` without a generation, Answer by permission ("Ways in") |
| `testing/FakeCallIntents.kt` (part 1) | edited: `answerInWindow()` |
| `android/service/src/main/AndroidManifest.xml` | edited: "The manifests" |
| `app/ZapFastApplication.kt` | edited: "Starting it" |
| `app/AvatarsModule.kt` | new: `@Binds Avatars` to item 21's `AvatarsFromRepository`, so the call window gets photos |
| `app/MainActivity.kt` | edited: the KDoc (two activities beside it) |
| `shell/MainShell.kt` | edited: "The shell", `MainShellViewModel` included |
| `shell/CallShell.kt` | new: `interface CallShell`, `CallShellViewModel`, `NoCallShell` ("The shell") |
| `shell/CallStarter.kt` | new: the starter |
| `android/app/src/main/res/values/strings.xml` | edited: `placeholder_calls` removed |
| `android/app/src/debug/kotlin/com/xenostar/zapfast/sample/SamplePages.kt` | edited: passes `{ NoCallShell }` and the `calls` slot's sample; sample pages for the call screen, the ringing screen and the Calls tab |
| `android/app/src/test/kotlin/com/xenostar/zapfast/shell/MainShellTest.kt`, `ChatsReturnTest.kt` | edited: pass `{ NoCallShell }` (or a fake) and stub `calls`; `ChatsViewModel` built with a `FakeCallAppAskStore` (and in `ChatsViewModelTest`); the Calls tab case expects the tab, not the placeholder |
| `android/app/src/test/kotlin/com/xenostar/zapfast/sample/SampleHostTest.kt` | edited: the Calls page, not "Your calls will live here." |
| `android/app/src/test/kotlin/com/xenostar/zapfast/shell/PlaceholderScreenshotTest.kt` and `android/app/src/test/snapshots/Calls-dark.png`, `Calls-light.png` | edited: the Calls case and its two images removed |
| `conv/TopBar.kt`, `ConversationUiState.kt`, `ConversationViewModel.kt`, `ConversationScreen.kt`; `ConversationExits` (`shell/`) | edited: the call button |
| `android/feature/conversation/src/main/res/values/strings.xml` | edited: `conversation_voice_call` |
| `info/ContactInfoScreen.kt`, `ContactInfoUiState.kt`, `ContactInfoViewModel.kt`, `InfoExits` (item 21) | edited: Voice |
| `android/feature/chatinfo/src/main/res/values/strings.xml` | edited: `info_voice` |
| `chats/newchat/NewChatScreen.kt`, `NewChatViewModel.kt`, `NewChatUiState.kt`, `NewChatExits` (items 21, 23) | edited: `NewChatMode.Call` |
| `chats/AnnounceSheet.kt`, `ChatsViewModel.kt`, `ChatsUiState.kt`, `ChatsScreen.kt` (item 16) | edited: `AnnounceWords`, `CallAppSheet` |
| `android/feature/chats/src/main/res/values/strings.xml` | edited: the sheet's and New call's words |
| `settings/privacy/PrivacyRoute.kt`, `PrivacyWords.kt`, `ChoiceRoute.kt` (item 23) | edited: "Who can call me" |
| `android/feature/settings/src/main/res/values/strings.xml` | edited: `privacy_calls`, `privacy_calls_lower`, `privacy_calls_everyone`, `privacy_calls_silence` |
| `media/MediaModule.kt` (part 1) | edited: the `EchoOverrides` rows AC-21's run finds |
| tests and images | each named in "Proof of part 2" and "Screenshots" |
| `docs/design/DESIGN.md` | edited in its own `DESIGN:` pull request before this part is built |
| `docs/system-review/06-calls.md`, `08-notifications-and-system.md`, `10-platform.md` | edited: the screens, the starter, the call window, the manifests |
| `docs/changes/040-voice-calls/build.md`, `docs/handover.md`, `docs/triage.md`, `CLAUDE.md` | edited, as every build does (the test and image counts) |

#### The call window (`calls/window/CallActivity.kt`; part 2 question 1)

- **One activity for both call screens,** `@AndroidEntryPoint class CallActivity : FragmentActivity()`, injecting
  `calls: CallRepository`, `unlockGate: ActivityUnlockGate`, `promptHost: PromptHost`, `appLock: AppLock`, `avatars:
  Avatars`. Item 26's part 2 adds video to this window instead of moving a call screen out of `MainActivity` (plan
  042, "Part 2").
- **Its task:** `taskAffinity="${applicationId}.calls"`, `launchMode="singleTask"`, `autoRemoveFromRecents="true"`,
  so a finished call leaves no card in Recents. While a call is up, its Recents card follows
  `appLock.recentsHidden`: on API 33 and later `setRecentsScreenshotEnabled(!hidden)`; on API 31 and 32
  `WindowManager.LayoutParams.FLAG_SECURE` while hidden, set and cleared in the window itself, since item 23's
  `SecureWindow` is in `:app`.
- **Over the lock screen:** a collector of `calls.session` in `onCreate` calls `setShowWhenLocked(true)` and, while
  the session is ringing, `setTurnScreenOn(true)`, on each change, so a call-back in an open window turns the screen
  on too. Both stay set until the window finishes. No other ZapFast screen shows over the lock screen.
- **Outside app lock:** item 23's cover belongs to `MainActivity`, so this window shows without unlocking ZapFast
  (spec "Leaving the call screen").
- **What it shows:** `enableEdgeToEdge()`, then `setContent { ZapTheme { CompositionLocalProvider(LocalAvatars
  provides avatars) { CallHost(…) } } }`; the screens pad by `WindowInsets.safeDrawing`. `CallHost` collects
  `calls.session`:
  - a session with `incoming` and phase `Incoming` shows the ringing screen;
  - any other session (live, or showing its end) shows the call screen;
  - `null` finishes the window, except while the ringing screen's "Write your own" field is open
    (`RingingUi.writing`): then the ringing screen stays, showing "Call ended", until Send or back.
  - `CallHost` keeps the last session's generation, so with a `null` session it still finds the ringing view model.
  - Each screen's view model is keyed by the call: `hiltViewModel<RingingViewModel>(key =
    "ringing-$generation")`, `hiltViewModel<CallViewModel>(key = "call-$generation")`, so nothing of one call carries
    into the next.
- **The screen stays on:** `Modifier.keepScreenOn()` on the call screen's root. At the ear, part 1's `ProximityLock`,
  held by the service, turns the screen off.
- **`callScreenShown`:** while the call screen is composed, `LifecycleStartEffect(Unit) { calls.callScreenShown(true);
  onStopOrDispose { calls.callScreenShown(false) } }` in `CallHost`, so the swap from the ringing screen to the call
  screen counts, and the "another device" words show only with it (part 1, "Ends").
- **Answer from the notification:** `onCreate` (when `savedInstanceState == null`) and `onNewIntent` read the action;
  `ACTION_ANSWER` sets `pendingAnswer: MutableState<Boolean>` to true, then `setIntent(Intent())`, so a recreation
  never answers twice. The ringing screen reads it in `LaunchedEffect(pendingAnswer)`, sets it false, then runs its
  Answer (the microphone request, then `answer()`). `CallHost` sets it false when an `Incoming` session leaves
  `Incoming` without it being used, so a later call-back is never answered by an old tap; one that arrives while the
  last call's end shows waits for the ringing session it came from.
- **Leaving** (the minimize button, system back on either screen): when `KeyguardManager.isKeyguardLocked` is true,
  `finish()`, which shows the lock screen (spec "Answer and decline"); otherwise `finish()` and start
  `packageManager.getLaunchIntentForPackage(packageName)` with `FLAG_ACTIVITY_NEW_TASK`, which brings ZapFast's own
  task to the front, as `ConnectionNotifications` does; item 23's cover asks for app lock there if it is on. A ringing
  call keeps ringing with its notification. Home moves the window to the background; the call goes on. Rotation keeps
  the state in the view models.
- **The unlock:** `onCreate` calls `promptHost.attach(this)` and `onDestroy` `promptHost.detach(this)`, as item 23
  has `MainActivity` do, since `BiometricPrompt` is built in `onCreate`; `onStart` calls `unlockGate.attach(this)` and
  `onStop` `unlockGate.detach(this)` ("The unlock").

#### Placing a call (`shell/CallStarter.kt`; part 2 question 2)

- **One starter for every call button:** `@Composable fun rememberCallStarter(shell: CallShell, snackbars:
  SnackbarHostState): CallStarter` with `fun call(chat: ChatId)`. Routes get it as `onCall: (ChatId) -> Unit`: the
  conversation (`ConversationExits`), contact info (`InfoExits`), the Calls tab (`CallsExits`) and New call
  (`NewChatExits`). No feature module depends on another for it.
- **The order:**
  1. `rememberMicRequest(onBeforeAsk = shell::expectReturn)` ("The microphone"); refused shows "Allow the microphone
     to make calls" with the action "Settings", which calls `shell.expectReturn()` and starts
     `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` for ZapFast's package.
  2. `shell.place(chat)`: `Placed` starts `CallWindow.intent(context, ACTION_OPEN)`; `NotConnected` shows "Connect to
     WhatsApp to make a call"; `CallUp` shows "You're already on a call"; `Blocked(firstName)` shows "Unblock {first
     name} to call them"; `NoButton` does nothing.
  - A second `call` while one waits for the microphone answer does nothing.
- **Refusals after placing:** `CallNotices.notice` (part 1's `placeErrors`, kept), shown by the shell's
  `SnackbarHost` once `MainActivity` is started and uncovered, after which the shell calls `takeNotice()`. The words
  are the ones above, so the core's own text never shows.
- **Haptics:** none on the call buttons; the call screen's End and the ringing screen's Answer play `Confirm`.

#### The microphone (`ds/component/MicRequest.kt`)

- `@Composable fun rememberMicRequest(onBeforeAsk: () -> Unit = {}): MicRequest` with `fun granted(): Boolean`
  (`ContextCompat.checkSelfPermission` for `RECORD_AUDIO`) and `suspend fun ask(): Boolean`, over
  `rememberLauncherForActivityResult(RequestPermission())`. `ask()` answers at once when granted; otherwise it calls
  `onBeforeAsk`, launches, and suspends until the result. It is asked each time it is needed and not granted, so a
  refused request asks again on the next call; when Android answers false at once after two refusals, the same words
  show (spec "Permissions").
- Item 14's part 2 uses the same function for voice notes. If `ds/component/MicRequest.kt` exists at build time, it is
  used unchanged when it has this shape, and given `onBeforeAsk` when it does not.

#### The call screen (`calls/call/`)

**`CallViewModel`** (`@HiltViewModel`) over `CallRepository`, `CallAudioState`, `Clock`:

- **State** (`CallUi`): `who: CallWho`, `line: StateLine`, `muted: Boolean`, `held: Boolean`, `route: CallRoute?`,
  `control: RouteControl` (part 1's `routeControl(routes)`), `routes: List<CallRoute>`, `note: CallNote?`, `level:
  Float`, `sheet: Boolean`, `ended: Boolean`.
- **`sealed interface StateLine { Calling; Ringing; Connecting; Timer(seconds: Long); OnHold; End(end: CallEnd) }`:**
  `Placing` and `Dialing` are `Calling`; `Ringing` and `Incoming` are `Ringing` (`Incoming` shows here only for the
  moment before the swap); `Accepted` and `Connecting` are `Connecting`; `Active` is `Timer`, or `OnHold` while `held`;
  `Ended` and `Failed` are `End`. The timer counts from `activeSinceMs` and ticks each second on the clock while active,
  held too. `toString`s hide the name.
- **Actions:** `toggleMute()` (`setMuted(!muted)`); `route()` (`Toggle`: `request` the speaker or the earpiece;
  `Sheet`: `sheet = true`); `choose(route)` (`request(route)`, `sheet = false`); `end()`. `sheet` turns false by itself
  when `control` stops being `Sheet`.
- **`callTimer(seconds): String`** in `CallWords.kt`: `m:ss` under an hour, `h:mm:ss` from an hour, with the locale's
  digits.

**`CallScreen`** (DESIGN VoiceCall, as the `DESIGN:` pull request changes it):

- **Background:** `surfaceContainerLow`, with a decorative `Box(Modifier.size(…).graphicsLayer { rotationZ = angle
  }.background(primaryContainer.copy(alpha = 0.35f), HeroShape.SoftBurst.toShape()))`, 1.6 times the screen's shorter
  side, centred behind the hero, `angle` from `rememberZapRotation(40_000)`, which stops under reduced motion.
- **Top row:** a 48 dp `ZapIconButton(keyboard_arrow_down, "Back to ZapFast")` (Leaving), then `lock` (16 dp) and
  "End-to-end encrypted" in `labelLarge onSurfaceVariant`, centred.
- **Hero:** a 220 dp `ZapHero(HeroShape.Cookie9, primary)` with a 196 dp `ZapHero(Cookie9, primaryContainer)` inside
  holding `CallPhoto(who, 196.dp)`: `ShapeAvatar(chatId, name, size, hero = true)`, which shows item 21's photo
  through `LocalAvatars` and the initials under it; a locked chat shows a filled 72 dp `lock` in
  `onPrimaryContainer` and no photo. While the line is `Timer`, `graphicsLayer { scaleX = s; scaleY = s }` with `s =
  1 + 0.06 × level`; no scale under reduced motion or while held.
- **Name:** `ZapType.screenTitle.copy(fontSize = 38.sp, lineHeight = 42.sp)`, `maxLines = 1` (2 when the font scale
  is 2 or more), `TextOverflow.Ellipsis`; "Locked chat" for a locked chat.
- **State line:** `titleLarge.tabular()`; the words of "Words".
- **Route chip:** an `AssistChip` with the route's icon (`call` for the earpiece, `volume_up`, `bluetooth_audio`,
  `headphones`) and words ("Phone", "Speaker", the headset's name or "Bluetooth", "Wired headset"); not tappable;
  hidden while `route` is null.
- **Note:** under the chip, `bodyMedium onSurfaceVariant`, centred, `liveRegion = Polite`, one at a time (part 1's
  `CallNotes`).
- **Controls:** `ZapCallControls(muted, onMute, route: RouteButton, onRoute, onEnd, labels)` ("The design system").
  `CallScreen` maps `control` and `route` to `RouteButton`: `Toggle` → `RouteButton.Toggle(route?.kind ==
  RouteKind.Speaker)`, `Sheet` → `RouteButton.Sheet(icon of route, `bluetooth_audio` while `route` is null)`, `None` → `RouteButton.None`. Mute and the speaker
  toggle play `ToggleOn` or `ToggleOff`; End plays `Confirm`.
- **The end:** while the line is `End`, the controls are disabled; the window closes after part 1's `END_SHOW_MS`,
  when the session turns `null`.
- **Landscape:** when the width is more than the height, a `Row`: the hero, name, line, chip and note on the start
  half, the controls on the end half; the same order for TalkBack.
- **TalkBack:** a hidden `liveRegion = Polite` node reads `callscreen_spoken_calling`, `_ringing`, `_connecting`,
  `_started`, `callscreen_on_hold` and each `callscreen_end_*` as the line changes; the timer itself is not a live
  region, so it is read only when focused.

**`AudioSheet`:** `AudioSheet` is a `ZapSheet` around a stateless `AudioSheetContent(routes, current, onChoose)`:
the title "Audio" in `titleLarge`; one row per route from `routes`, in Android's order, each a `selectable` row with
`Role.RadioButton`, the route's icon and words, and a `RadioButton` checked on the current route; a tap calls
`choose(route)`.

#### The ringing screen (`calls/ringing/`)

**`RingingViewModel`** (`@HiltViewModel`) over `CallRepository`, `QuickReplies`, `MobileCall`, `SavedStateHandle`:

- **State** (`RingingUi`): `who: CallWho`, `generation: Long`, `micRefused: Boolean`, `warning: Boolean`, `writing:
  Boolean`, `draft: String`, `ended: Boolean`, `closing: Boolean`. `warning` is `MobileCallWarning.shows(
  Build.MANUFACTURER, Build.MODEL, mobileCall.inMobileCall.value)`, updated as `inMobileCall` changes.
- **Answer:** the screen owns `val mic = rememberMicRequest()` and runs `if (mic.ask()) viewModel.answer() else
  viewModel.micRefused()`; `micRefused()` sets `micRefused` and the call keeps ringing; `answer()` calls
  `calls.answer()`, and the session's next phase swaps the window to the call screen.
- **Decline:** `calls.decline()`; the window closes when the session clears.
- **A preset chip:** `quickReplies.reply(chat, generation, text).await()`: true sets `closing` (the window finishes),
  false leaves the screen ringing.
- **Write your own:** `writing = true` shows the field; back returns to the chips; Send calls `reply` with the draft
  and closes the same way; Send is disabled while the draft is blank. `draft` and `writing` are in `SavedStateHandle`.
- **The call stops while writing:** `ended = true` once the session for `generation` is no longer ringing; the ringing
  screen stays with the state "Call ended" (see "The call window"); Send then sends (part 1's `reply` does that by
  itself) and closes, and back closes the window.

**`RingingScreen`** (DESIGN IncomingCall, as the `DESIGN:` pull request changes it):

- `surfaceContainerLowest`, with a decorative halo `Box` in `HeroShape.Sunny` and `primaryContainer`, 1.4 times the
  hero's size, behind it, turned by `rememberZapRotation(24_000)`; the chip "ZapFast · voice call" (`AssistChip`,
  filled `bolt` in `primary`); a 200 dp `ZapHero(HeroShape.Clover4, primaryContainer)` holding `CallPhoto(who,
  200.dp)` (or `lock`), scaled by `rememberZapBreathing()`. Under reduced motion the halo does not turn and the hero
  does not breathe.
- The name in `displayHero` (`maxLines = 2`, ellipsis); "Incoming voice call" in `bodyLarge`.
- **Quick replies:** a `FlowRow` of `SuggestionChip`s with the four presets and "Write your own" (`edit`). Writing
  swaps them for a `ZapIconButton(arrow_back, "Back to quick replies")`, an `OutlinedTextField` with the placeholder
  "Message", and a trailing `ZapIconButton(send, "Send")`.
- **Lines above the buttons:** "Allow the microphone to answer calls" (`error`) while `micRefused`; "Answering ends
  your mobile call" (`onSurfaceVariant`) while `warning`.
- **Buttons:** Decline, an 88 dp tall pill in `error` with filled `call_end`, and Answer, 88 dp tall with radius 30 dp
  in `primary` with filled `call`, side by side with 16 dp between; each is a plain button (spec "Accessibility").

#### The unlock (`data/calls/ActivityUnlockGate.kt`, item 23's `BiometricAuthenticator`)

- **`@Singleton class ActivityUnlockGate @Inject constructor(@ApplicationContext context: Context, keyguard:
  KeyguardUnlockGate, appLock: AppLock, authenticator: Authenticator, @ApplicationScope scope: CoroutineScope)`** with
  `attach(activity: Activity)` and `detach(activity)`, holding a `WeakReference`. `locked = combine(keyguard.locked,
  appLock.locked) { a, b -> a || b }.stateIn(scope, Eagerly, false)`.
- **`unlock()`:** with the keyguard locked, `activity.getSystemService(KeyguardManager::class.java)
  .requestDismissKeyguard(activity, callback)`, suspended
  until `onDismissSucceeded` (go on), `onDismissCancelled` or `onDismissError` (answer false); no attached activity
  answers false. Then, while `appLock.locked`, `authenticator.authenticate()`. True only when both pass. This is item
  23's "Ways in that later parts add" row for item 25.
- **Two activities for item 23's prompt:** `BiometricAuthenticator` keeps an ordered list of attached activities
  (weak references); `detach(activity)` removes only that one; `authenticate()` uses the most recently attached
  activity whose lifecycle is at least `STARTED`, and the next most recent when that one is not. Both activities keep
  item 23's attach in `onCreate` and detach in `onDestroy`, so a prompt is built where `BiometricPrompt` needs it and
  a stop while a prompt shows (the screen off, the PIN pad) does not cancel it. So closing the call window never
  leaves `MainActivity` without a prompt.

#### The bar (`ds/component/ReturnBar.kt`, `shell/MainShell.kt`; part 2 question 3)

- **`ZapReturnBar(text: String, onClick: () -> Unit)`:** 40 dp tall plus the status bar's inset, full width,
  `primaryContainer`, `call` (filled, 18 dp) and the text in `labelLarge.tabular()`, centred; one `clickable` with
  `Role.Button`, spoken as its text.
- **In the shell:** the root `Box` becomes a `Column`: the bar, then the `Box` with `NavDisplay` and the nav bar,
  which takes `consumeWindowInsets(WindowInsets.statusBars)` while the bar shows, so each screen's top bar (which pads
  by the status bar) moves down by the bar's height and nothing is covered.
- **When:** while `session != null`, not ringing (`!(incoming && phase == Incoming)`), not in picture in picture
  (`pictureInPicture.active` false), and ZapFast not covered by item 23's lock. The call window is another activity,
  so it never shows there.
- **Words:** "Return to call · 2:14" while active (`callTimer` of `CallShell.elapsed`), "Return to call" before; a tap
  starts `CallWindow.intent(context, ACTION_OPEN)`. It slides in and out with `zapSpatial`; under reduced motion it
  fades with `fadeIn(zapEffects())` and `fadeOut(zapEffects())`.

#### The Calls tab (`calls/list/`)

**`CallsViewModel`** (`@HiltViewModel`) over `CallLogRepository`, `CallsSeen`, `MissedCalls`, `FullScreenAccess`,
`CallDeletions`, `AppLock`, `Clock`, `ZoneProvider`:

- **State** (`CallsUi`): `filter: CallFilter` (`All`, `Missed`), `rows: List<CallRowUi>?` (null until the first
  answer), `card: Boolean`, `empty: CallsEmpty?` (`enum class CallsEmpty { NoCalls, NoMissed }`), `dialog:
  CallRowUi?`. `CallRowUi(entry, who, icon, missed, time: CallTime, length: CallLength?, video: Boolean, callable:
  Boolean)`; `length` only for answered calls (`Answered`, `AnsweredElsewhere` with a duration over 0); `callable` for
  1:1 rows. `Missed` keeps rows with `missed`.
- **Opening** (spec "All is the default each time the tab opens"): `opened()` runs when the shell makes `CallsKey`
  the top from another top-level key, and on `LinkOpen.ShowCalls`. The shell passes `openings: Int` (`MainShellViewModel.callsOpenings`), which
  it raises in `select(CallsKey)` from another tab; `CallsRoute` calls `opened(openings)` in
  `LaunchedEffect(openings)`, and `opened(n)` does nothing when `n` is not above the last value it handled (kept in
  `SavedStateHandle`), so the entry coming back into composition from contact info or a chat changes nothing. It calls
  `seen.callsOpened()`, `missed.callsOpened()` and sets `filter = All`. Coming back from contact info or a chat opened
  from the tab keeps the filter and calls nothing.
- **The card:** `card = !fullScreen.allowed()`, read in `opened()` and on each resume (`LifecycleResumeEffect`), so
  coming back from the setting hides it. `allow(context)` calls `appLock.expectReturn()` and
  `fullScreen.openSettings(context)`.
- **Delete:** `askDelete(row)` sets `dialog = row`; `confirmDelete()` calls part 1's `CallDeletions.delete(entry)` and
  clears `dialog`; `cancelDelete()` clears it.

**`CallsRoute(scroll: NestedScrollConnection, bottom: Dp, openings: Int, exits: CallsExits)`** with `class
CallsExits(val onCall: (ChatId) -> Unit, val onNewCall: () -> Unit, val onOpenContactInfo: (String) -> Unit, val
onOpenChat: (ChatId) -> Unit)`; the list takes `nestedScroll(scroll)`, so the nav bar hides on scroll as on Chats.

**`CallsScreen`** (DESIGN Calls):

- `ZapLargeTitleBar("Calls", rememberZapLargeTitleBarState())`, tied to the list's scroll as `ChatsScreen` does;
  under it `ZapButtonGroup(2, …)` with "All" and "Missed", 16 dp from the edges.
- **The card,** first in the list while `card`: a `surfaceContainerHigh` card with radius 24 dp: "Calls can't show on
  your lock screen" in `titleMedium`, its line in `bodyMedium`, and `ZapButton(style = ZapButtonStyle.Tonal)` "Allow".
- **Rows** (`LazyColumn` keyed by `entry.id`, 72 dp), with item 21's `AvatarRequests(listState) { chatOf(it) }` beside
  the list:
  - a 48 dp `ShapeAvatar` (photo through `LocalAvatars`; a group's for a group row);
  - the name in `bodyLarge`, `error` when `missed`, one line with ellipsis (two at 200 % text);
  - under it a 16 dp icon (`call_received` in `tertiary`, `call_made` in `primary`, `call_missed` in `error`) and the
    time line in `bodyMedium onSurfaceVariant`;
  - at the end, on `callable` rows, `ZapTonalIconButton(call, "Call {name}")`.
  - A tap opens contact info for a 1:1 row (`exits.onOpenContactInfo(person)`) or `exits.onOpenChat(chat)` for a
    group row; a long-press calls `askDelete(row)`. The dialog is an `AlertDialog` with the spec's title and text,
    "Cancel" and "Delete".
- **The time line** (`CallRowText.kt`): the day from part 1's `callTime` and the time with the phone's 12- or 24-hour
  setting (`DateFormat.is24HourFormat`, read on each resume), each with `DateFormat.getBestDateTimePattern(locale,
  skeleton)` as change 015's `TimeFormats` (`chats/TimeLabel.kt`) does, with its `Hm` and `hm` skeletons:
  - `Today` → `calls_today` ("Today, 09:15"); `Yesterday` → `calls_yesterday`;
  - `ThisWeek` → the skeleton `EEE` and the time, joined by `calls_day_time` ("Mon, 14:30");
  - `ThisYear` → `dMMM` ("12 Dec, 10:00"); `Earlier` → `dMMMy` ("12 Dec 2025, 10:00"), joined the same way;
  - with a length, `calls_with_length` joins it: `calls_secs`, `calls_mins`, `calls_hours` ("Today, 09:15 · 12 min");
  - a video call starts with `calls_video` ("Video · Today, 09:15").
- **Spoken row:** `calls_row_spoken` ("{name}, {kind}, {time}"), kind from the six `calls_kind_*`, and the time as the
  spec writes it ("Ada, missed call, today 09:15"): the day word from `calls_spoken_today` and `calls_spoken_yesterday`
  in lower case with no comma; the other spans as the line reads them. The length and "Video" are not spoken; the
  kind says video.
- **The button:** `ZapMediumFab(add_call, "New call")` at the bottom end, padded by `bottom` (the nav bar's room) plus
  16 dp; a tap calls `exits.onNewCall`. The list's bottom content padding is `bottom` plus 96 dp (the button's 80 dp
  plus 16 dp).
- **Empty:** `EmptyState(call, "No calls yet", "Calls you make and get here or on your phone show up here.")` under
  All; `EmptyState(call, "No missed calls", body = "")` under Missed; while `rows` is null, a centred
  `ZapLoadingIndicator`.
- **Live:** rows come from part 1's `rows`; the keyed `LazyColumn` keeps the first visible row in place when rows are
  added above it.

#### The design system

- **`ZapCallControls(muted: Boolean, onMute: () -> Unit, route: RouteButton, onRoute: () -> Unit, onEnd: () -> Unit,
  labels: CallControlLabels)`** (`ds/expressive/CallControls.kt`): a `surfaceContainerHigh` container with radius 40
  dp and 16 dp padding; an M3E connected `ButtonGroup` of two 72 dp toggle buttons, Mute (`mic`, `labels.mute`; muted:
  filled `mic_off` on `primaryContainer`, `labels.unmute`) and the route button; under it a full-width 72 dp pill in
  `error` with filled `call_end` and `labels.end`.
  - `sealed interface RouteButton { data class Toggle(val speakerOn: Boolean); data class Sheet(val icon: ZapIcon);
    data object None }`. `Toggle`: `volume_up`, `labels.speaker`, checked on `primaryContainer` while `speakerOn`;
    `Sheet`: its icon, `labels.audio`; `None`: disabled `call`, `labels.phone`.
  - `data class CallControlLabels(mute, unmute, speaker, audio, phone, end: String)`, so the words stay in
    `:feature:calls`.
- **`ZapMediumFab(icon: ZapIcon, label: String, onClick: () -> Unit)`** (`ds/expressive/MediumFab.kt`): M3E
  `MediumFloatingActionButton`, 80 dp, `primaryContainer`, the icon at 28 dp, spoken by `label`.

#### New call (`chats/newchat/`; items 21 and 23)

- **`NewChatMode.Call`** on item 23's `NewChatMode`: the title "New call"; the subtitle as New chat's ("{n}
  contacts"); no top rows, no own row, no "Message" row; each row ends with `ZapTonalIconButton(call, "Call {name}")` (`new_call_person`);
  a tap on the row or its button calls `exits.onCall(ChatId(contact.id))`, then `exits.onBack()`, so back from the
  call returns to the Calls tab. Search and the fast scroller are New chat's.
- **`NewChatExits`** gains `onCall: (ChatId) -> Unit = {}`.
- **The shell:** `data object NewCallKey : ShellKey` (from the side), pushed over `CallsKey` by `openNewCall()`, calls
  `NewChatRoute(mode = NewChatMode.Call, exits)` directly, as item 23's `BlockPickKey` does; `MainShellTest` checks the
  key only.

#### The conversation and contact info

- **Conversation:** `ConversationUiState.callable` is `callable(chatId, ownIds)` (direct, not the owner's own chat), with `ownIds`
  from `ConversationRepository.ownIds`, as for contact info.
  `TopBar` gains `onCall: (() -> Unit)?`; when set, a 48 dp `ZapIconButton(call, "Voice call")` sits before item 18's
  overflow. `ConversationExits` gains `onCall: (ChatId) -> Unit`, and the route passes `{ exits.onCall(chatId) }` when
  `callable`. A blocked person keeps the button; the starter shows the notice.
- **Contact info:** item 21's `ZapActionGroup` gains Voice (`call`) after Message and Search (spec "Placing a call"),
  shown when `ContactInfoUiState.callable` is `callable(ChatId(person), ownIds)`; a tap calls
  `exits.onCall(ChatId(person))`, never the chat contact info came from. `InfoExits` gains `onCall: (ChatId) -> Unit`.
  The owner's own contact info has none.

#### Which app rings (`chats/`; spec "Which app rings")

- **`CallAppAskStore`:** `interface CallAppAskStore { val asked: Flow<Boolean>; suspend fun markAsked() }` in
  `filesDir/datastore/calls_app_asked.pb`, with item 16's rules (missing is false; corrupt or unreadable is true; kept
  on unlink).
- **When:** in `ChatsViewModel`. `onShown()` snapshots item 16's flag into `announceAskedAtOpen: Boolean?`. The calls
  sheet opens the first time in an opening that all of these hold:
  - linked;
  - `CallAppAskStore.asked` false;
  - `announceAskedAtOpen` true (item 16's flag was already set when this opening began, so the two never show in one
    opening);
  - `OfficialApp.installed()` known;
  - `onTop` true and `LinkRouter.state` null.
  - Then it writes `markAsked()` at once and, when installed, sets `callAppOpen`; a phone with no official app is
    never asked.
- **The sheet:** `data class AnnounceWords(@StringRes title, text, whatsappName, whatsappText, whatsappButton,
  zapfastName, zapfastText, zapfastButton: Int)` is new here, with `AnnounceWords.Messages` (item 16's keys) and
  `AnnounceWords.Calls`. Item 16's `AnnounceSheetContent` takes it; `AnnounceSheet` passes `Messages`, so item 16's
  images stay the same; the new `CallAppSheet` in `chats/AnnounceSheet.kt` passes `Calls`. The settings buttons call
  `appLock.expectReturn()`, then item 16's `NotificationSettings` intents; Not now closes it. `onCallAppClosed()` clears
  `callAppOpen`.

#### Who can call me (`settings/privacy/`, item 23; part 2 question 4)

- Item 23's Privacy screen leaves its "Calls" section to this part. `PrivacyRoute.kt` gains one row "Who can call me"
  with the choice's words as its subtitle ("Everyone" or "Silence unknown callers"), opening item 23's
  `PrivacyChoiceKey(PrivacyKind.Calls)`; `ChoiceRoute.kt` takes `Calls` with those two choices, titled "Who can call
  me"; `PrivacyWords.kt` names the row. Reading, saving, greying out and the failure words are item 23's: the failure
  reads "Couldn't change who can call me. Try again.", from item 23's pattern with `privacy_calls_lower`. The
  choices read `privacy_calls_everyone` and `privacy_calls_silence`, unless item 23 already has keys for them.

#### Starting it (`service/calls/CallsStarter.kt`, `app/ZapFastApplication.kt`)

- **`@Singleton class CallsStarter @Inject constructor(@ApplicationContext context, channels: CallChannels, telecom:
  TelecomCalls, calls: CallRepository, log: CallLogRepository, phoneOnly: PhoneOnlyCalls, missed: MissedCalls,
  notices: CallNotices, lifecycle: CallsLifecycle, poster: CallPoster, ringing: CallRinging, foreground:
  AppForeground, @ApplicationScope scope)`** with `fun start()`, guarded by an `AtomicBoolean`.
- **Order:** `channels.create()`; `telecom.register()`; the repositories and `notices` are already collecting from
  construction; `lifecycle.start()`, `poster.start()`, `ringing.start()`; then one collector of
  `calls.session.filterNotNull().distinctUntilChangedBy { it.call.generation }`, so a call-back that replaces an end
  counts. Each new call starts `CallService.start(context, session)` (part 1's fallback covers a refused start), and an
  incoming one while `foreground.started.value` is true (any ZapFast activity started) also starts
  `CallWindow.intent(context, ACTION_RING)` with `FLAG_ACTIVITY_NEW_TASK` (spec "Ringing").
- **Where:** `ZapFastApplication.onCreate`, after item 16's `NotificationsStarter.start()`, under the same
  `startsNotifications(processName, packageName, fingerprint)` check, so it runs in the main process only and never
  under Robolectric. The KDoc names what starts.

#### Ways in (`service/calls/ServiceCallIntents.kt`)

- **`ringing()`, `openCall()`, `answer()`:** `PendingIntent.getActivity` for `CallWindow.intent(context, action)` with
  `ACTION_RING`, `ACTION_OPEN`, `ACTION_ANSWER` and request codes 7101, 7102, 7103, `FLAG_IMMUTABLE or
  FLAG_UPDATE_CURRENT`, so the three never merge. Part 1's `ringing(generation)` loses its parameter; the window reads only the session.
- **Answer without the microphone:** part 1's `CallIntents` (`notify/`) gains `answerInWindow()`, which
  `ServiceCallIntents` builds as `answer()` above, and part 1's `answer()` stays the service action. `CallNotifications
  .ringing()` (`notify/`) checks `RECORD_AUDIO` when it builds the notification: granted uses `answer()`; not granted
  uses `answerInWindow()`, which shows the ringing screen and
  runs its Answer (the request, then `answer()`), since a service cannot ask for a permission and Android forbids
  starting an activity from a notification's service action.
- **`openCalls()`, `openLockedChats()`:** an `ACTION_VIEW` intent to `MainActivity`, as item 16's addresses are, with
  data `zapfast-notify://open/calls` and
  item 23's `zapfast-notify://open/locked`, through item 16's `LinkRouter.openNotification(uri)`; `open/calls` sets
  `LinkOpen.ShowCalls`. It waits behind item 23's cover like every way in; the shell does `select(CallsKey)` (giving
  `[ChatsKey, CallsKey]`) for `ShowCalls`, raises `openings`, and calls `consume()`.

#### The shell (`shell/MainShell.kt`, `shell/CallShell.kt`)

- **`interface CallShell { val session: StateFlow<CallSession?>; val badge: StateFlow<Int>; val elapsed:
  StateFlow<Long?>; val notice: StateFlow<PlaceResult?>; fun takeNotice(); fun expectReturn(); suspend fun
  place(chat: ChatId): PlaceResult }`.** `@HiltViewModel class CallShellViewModel @Inject constructor(calls: CallRepository, notices:
  CallNotices, seen: CallsSeen, appLock: AppLock, clock: Clock) : ViewModel(), CallShell`; `elapsed` ticks each second from
  `activeSinceMs` while `Active`, null otherwise. `object NoCallShell : CallShell` (no session, badge 0) for the
  sample shell and tests.
- **`MainShell`** gains `callShell: @Composable () -> CallShell = { hiltViewModel<CallShellViewModel>() }` and
  `calls: @Composable (NestedScrollConnection, Dp, Int, CallsExits) -> Unit = { s, b, o, e -> CallsRoute(s, b, o, e)
  }`, as `pictureInPictureClosed` and `chats` are.
- **`MainShellViewModel`** is edited: `callsOpenings: Int` by `mutableIntStateOf(0)`, a name apart from its private
  `openings` counter (110), raised by `select(CallsKey)` from another tab and by `ShowCalls`; `openNewCall()` pushes
  `NewCallKey`; `openContactInfo` from `CallsKey`. `MainShellTest` covers each.
- **`SnackbarHost`:** `val snackbars = remember { SnackbarHostState() }` and `SnackbarHost(snackbars,
  Modifier.align(BottomCenter).padding(bottom = if (top is TopLevelKey) bottom else 16.dp + navigation bar
  inset).imePadding())`, the last child of the inner `Box`. If item 23 has added the shell's host, that one is used.
  The chat list's own host (item 17) stays for its notices.
- **`CallsKey`** draws `calls(navBar.connection, bottom, openings, CallsExits(onCall = starter::call, onNewCall =
  ::openNewCall, onOpenContactInfo = ::openContactInfo, onOpenChat = ::open))` in place of `PlaceholderDestination`;
  `placeholder_calls` is removed.
- **`openContactInfo(person)`** (item 21) also opens from `CallsKey`, with `chat = null`; Message from it then calls
  `open(personChat)`.
- **The badge:** `ZapNavItem(ZapIcons.Call, nav_calls, badge = badgeText(badge))`, with `badgeText(0) = null`, `1..99`
  as the number and over 99 "99+", in the locale's digits.
- **The starter, the bar and the call notice,** as above.

#### The manifests

- **`android/service/src/main/AndroidManifest.xml`:** `MANAGE_OWN_CALLS`, `FOREGROUND_SERVICE_PHONE_CALL`,
  `FOREGROUND_SERVICE_MICROPHONE`, `USE_FULL_SCREEN_INTENT`; `<service android:name=".calls.CallService"
  android:exported="false" android:foregroundServiceType="phoneCall|microphone" />`. `WAKE_LOCK`, `RECORD_AUDIO` and
  `MODIFY_AUDIO_SETTINGS` come from `:core:media` (item 14's part 1).
- **`android/feature/calls/src/main/AndroidManifest.xml`:** `<activity android:name=".window.CallActivity"
  android:exported="false" android:taskAffinity="${applicationId}.calls" android:launchMode="singleTask"
  android:autoRemoveFromRecents="true"
  android:configChanges="screenSize|smallestScreenSize|screenLayout|orientation"
  android:windowSoftInputMode="adjustResize" />`.
- `androidx.core.telecom` brings its own service entries; item 15's `MergedManifestTest` checks every line here.

#### Words

In `android/feature/calls/src/main/res/values/strings.xml`, as the spec gives them; an apostrophe is written `\'`. No
key repeats a part 1 key in `:core:notifications`. First names: `callscreen_note_no_sound`, `_not_through`, `_video`,
`call_blocked`; names (F-CON-1): `calls_call_person`, `calls_row_spoken`. Never logged.

| Key | Text |
|---|---|
| `callscreen_back` | Back to ZapFast |
| `callscreen_encrypted` | End-to-end encrypted |
| `callscreen_calling` | Calling… |
| `callscreen_ringing` | Ringing… |
| `callscreen_connecting` | Connecting… |
| `callscreen_on_hold` | On hold |
| `callscreen_end_ended` | Call ended |
| `callscreen_end_no_answer` | No answer |
| `callscreen_end_busy` | Busy |
| `callscreen_end_declined` | Declined |
| `callscreen_end_answered_elsewhere` | Answered on another device |
| `callscreen_end_declined_elsewhere` | Declined on another device |
| `callscreen_end_failed` | Couldn't connect |
| `callscreen_end_lost` | Connection lost |
| `callscreen_spoken_calling` | Calling |
| `callscreen_spoken_ringing` | Ringing |
| `callscreen_spoken_connecting` | Connecting |
| `callscreen_spoken_started` | Call started |
| `callscreen_route_phone` | Phone |
| `callscreen_route_speaker` | Speaker |
| `callscreen_route_bluetooth` | Bluetooth |
| `callscreen_route_wired` | Wired headset |
| `callscreen_audio_title` | Audio |
| `callscreen_note_muted` | You're muted |
| `callscreen_note_no_sound` | No sound is arriving from %1$s |
| `callscreen_note_not_through` | %1$s's audio isn't getting through |
| `callscreen_note_video` | %1$s wants to switch to video. Video calls aren't in ZapFast yet. |
| `callscreen_mute` | Mute |
| `callscreen_unmute` | Unmute |
| `callscreen_speaker` | Speaker |
| `callscreen_audio` | Audio |
| `callscreen_end_button` | End call |
| `callscreen_locked_chat` | Locked chat |
| `ringing_chip` | ZapFast · voice call |
| `ringing_incoming` | Incoming voice call |
| `ringing_write_own` | Write your own |
| `ringing_write_back` | Back to quick replies (added here; not in the spec) |
| `ringing_write_hint` | Message (added here; not in the spec) |
| `ringing_send` | Send |
| `ringing_decline` | Decline |
| `ringing_answer` | Answer |
| `ringing_mic` | Allow the microphone to answer calls |
| `ringing_mobile_warning` | Answering ends your mobile call |
| `calls_title` | Calls |
| `calls_all` | All |
| `calls_missed` | Missed |
| `calls_empty_title` | No calls yet |
| `calls_empty_text` | Calls you make and get here or on your phone show up here. |
| `calls_empty_missed` | No missed calls |
| `calls_card_title` | Calls can't show on your lock screen |
| `calls_card_text` | Allow full-screen notifications so calls ring over the lock screen. |
| `calls_card_allow` | Allow |
| `calls_today` | Today, %s |
| `calls_yesterday` | Yesterday, %s |
| `calls_day_time` | %1$s, %2$s |
| `calls_with_length` | %1$s · %2$s |
| `calls_video` | Video · %s |
| `calls_secs` | %d sec |
| `calls_mins` | %d min |
| `calls_hours` | %1$d hr %2$d min |
| `calls_spoken_today` | today %s |
| `calls_spoken_yesterday` | yesterday %s |
| `calls_row_spoken` | %1$s, %2$s, %3$s |
| `calls_kind_missed` | missed call |
| `calls_kind_incoming` | incoming call |
| `calls_kind_outgoing` | outgoing call |
| `calls_kind_missed_video` | missed video call |
| `calls_kind_incoming_video` | incoming video call |
| `calls_kind_outgoing_video` | outgoing video call |
| `calls_call_person` | Call %s |
| `calls_new_call` | New call |
| `calls_delete_title` | Delete this call from the list? |
| `calls_delete_text` | Removes it from this list on ZapFast only. It stays in the chat and on your phone. |
| `calls_delete` | Delete |
| `calls_cancel` | Cancel |
| `call_return` | Return to call |
| `call_return_timer` | Return to call · %s |
| `call_mic_place` | Allow the microphone to make calls |
| `call_settings` | Settings |
| `call_not_connected` | Connect to WhatsApp to make a call |
| `call_up` | You're already on a call |
| `call_blocked` | Unblock %s to call them |

The shell reads the starter's and the bar's words from `:feature:calls`. Elsewhere:

| Module | Key | Text |
|---|---|---|
| `:feature:chats` | `call_app_title` | Which app should ring for calls? |
| `:feature:chats` | `call_app_text` | WhatsApp is also on this phone. If both ring, you'll hear each call twice. |
| `:feature:chats` | `call_app_zapfast_text` | Turn off WhatsApp's call notifications so only ZapFast rings. |
| `:feature:chats` | `call_app_whatsapp_text` | Turn off ZapFast's Incoming calls channel so only WhatsApp rings. |
| `:feature:chats` | `call_app_open_whatsapp` | Open WhatsApp settings |
| `:feature:chats` | `call_app_open_zapfast` | Open ZapFast settings |
| `:feature:chats` | `new_call_title` | New call |
| `:feature:chats` | `new_call_person` | Call %s |
| `:feature:conversation` | `conversation_voice_call` | Voice call |
| `:feature:chatinfo` | `info_voice` | Voice |
| `:feature:settings` | `privacy_calls` | Who can call me |
| `:feature:settings` | `privacy_calls_lower` | who can call me |
| `:feature:settings` | `privacy_calls_everyone` | Everyone |
| `:feature:settings` | `privacy_calls_silence` | Silence unknown callers |

The sheet's "ZapFast", "WhatsApp" and "Not now" are item 16's keys.

#### Screenshots

Roborazzi, each in dark, light, right to left and 200 % text (4 images a state), on DESIGN §12 sample data:

| Test | States | Images |
|---|---|---|
| `calls/call/CallScreenScreenshotTest.kt` | Calling; the timer with a note; On hold; an end; landscape | 20 |
| `calls/call/AudioSheetScreenshotTest.kt` (`AudioSheetContent`) | three routes | 4 |
| `calls/ringing/RingingScreenScreenshotTest.kt` | the chips; writing; the two lines; locked | 16 |
| `calls/list/CallsScreenScreenshotTest.kt` | rows of every kind; Missed; empty; the card | 16, plus 1 AMOLED of the rows (DESIGN §13) |
| `ds/component/ReturnBarScreenshotTest.kt` | one | 4 |
| `ds/expressive/CallControlsScreenshotTest.kt` | not muted with the toggle; muted with the sheet; none | 12 |
| `chats/CallAppSheetScreenshotTest.kt` | one | 4 |
| `chats/newchat/NewChatScreenshotTest.kt` (item 21) | the call mode added | 4 |
| `shell/ReturnBarInsetsScreenshotTest.kt` (`:app`) | Chats, Updates, Settings, a conversation, contact info with the bar showing (dark only) | 5 |

Re-recorded, the same count: item 18's conversation top bar images (the call button) and item 21's contact info
images (Voice). Removed: `Calls-dark.png`, `Calls-light.png`. 86 new images, 2 removed; `CLAUDE.md`'s count moves by
84. Each is compared by eye with docs/design/screens/ before it is committed. The screen recordings DESIGN §13 asks
for (the turning background, the breathing hero, the bar's slide) are part of the hands-on run.

#### Document edits of part 2

- **DESIGN** (its own `DESIGN:` pull request, merged before this part is built; part 2 question 6):
  - §10 rows 46 to 48 name `CallActivity` for VoiceCall, IncomingCall and VideoCall;
  - §11 VoiceCall without add person, camera and more (items 31 and 26), with the notes under the chip and "On hold";
  - §11 IncomingCall's chips as the four presets and "Write your own";
  - §11 Calls' trailing button as call only, and the full-screen card;
  - §8 a "Return bar" row (40 dp plus the status bar, full width, `primaryContainer`, at the top of every screen in the
    main window), "active call" taken out of the Floating ongoing card's uses, and `ZapCallControls` and
    `ZapMediumFab`.
- **System reviews** 06, 08 and 10, as "Files that change".

#### Product document edits for the owner (part 2)

The PRD and TRD are the owner's. The build session lists these in its pull request for the owner to make:

- **PRD D-25:** two activities beside `MainActivity`: `ShareActivity` and `CallActivity`, which holds ringing and the
  call (in place of `IncomingCallActivity`); a changelog row.
- **TRD §6.5:** the navigation list without `InCallKey`.
- **TRD §7.10:** `IncomingCallActivity` becomes `CallActivity`, holding both call screens.

#### Order of work

Each step ends green: `.\gradlew :core:designsystem:test :core:data:test :service:test :feature:calls:test
:feature:chats:test :feature:chatinfo:test :feature:conversation:test :feature:settings:test :app:test`, with
`recordRoborazziDebug` for the step's new images, then `spotlessCheck detekt lint test verifyRoborazziDebug`.

1. The `DESIGN:` pull request, merged (part 2 question 6).
2. The design system: `ZapCallControls`, `ZapMediumFab`, `ZapReturnBar`, `rememberMicRequest`, the `headphones` icon
   (`node android/core/designsystem/tools/fetch-assets.mjs` with the pinned font and icon commits as change 019 used
   them), with their tests and screenshots.
3. "Additions to part 1" in `:core:data` and their fakes, apart from `ActivityUnlockGate` and `CallWindowNameTest`
   (step 4); `BiometricAuthenticator`'s second activity;
   `TelecomCallAudio`; the `:service` manifest's permissions.
4. The call window (`CallActivity`, `CallHost`), the call screen, the Audio sheet, the ringing screen,
   `ActivityUnlockGate`, the `:feature:calls` manifest; then `ServiceCallIntents`, `CallService`'s manifest entry,
   `CallsStarter` and `ZapFastApplication`, so nothing rings before the window exists.
5. The shell: `CallShell`, the starter, the notice, the `SnackbarHost`, the bar, the Calls tab, New call, the badge,
   the ways in, the sample shell and the shell tests.
6. The conversation's and contact info's buttons, the which-app sheet, the Privacy row.
7. The screenshots, the hands-on runs, `MobileCallWarning` from AC-9, `EchoOverrides` from AC-21, the documents, the
   pull request.

#### Risks of part 2

- **The other items' part 2s may move names:** the check before building (part 2 question 8) renames this part's
  references; what each screen does stays the same.
- **The bar and the screens' insets:** a screen that reads the raw status-bar inset, not through
  `windowInsetsPadding`, would sit under the bar. `ReturnBarInsetsScreenshotTest` covers the top-level screens, a
  conversation and contact info; any screen that slips is changed to pad by `WindowInsets.statusBars`.
- **A second task for calls:** Recents shows the call window as its own card while a call is up. Accepted: item 26's
  picture in picture needs the call window in its own task. `autoRemoveFromRecents` takes the card away after the
  call.
- **`requestDismissKeyguard` with a PIN:** some phones show the PIN pad over the call window; the hands-on run checks a
  quick reply from the lock screen on both phones.
- **The microphone request over the lock screen:** Android may ask for an unlock before its permission dialog shows;
  the hands-on run answers from the lock screen with the microphone not granted.
- **`AudioManager.mode`** may read `MODE_IN_COMMUNICATION` for another app's internet call; the warning then does not
  show. Accepted: the warning is only for mobile calls.
- **The microphone in the background:** part 1's risk; the hands-on run answers from the notification with ZapFast in
  the background, with the microphone granted and not.

#### Proof of part 2

Unit and Robolectric tests run in `.\gradlew test`. The hands-on run is on both phones, only with the test contact
chat named for the run, the person told beforehand (AC-27).

| AC | Proof |
|---|---|
| AC-1 | `shell/CallStarterTest.kt` (fake `CallShell`): each route's `onCall` reaches `place`; `Placed` starts the call window's `ACTION_OPEN`; `conv/TopBarTest.kt`: the button for a direct chat, none for a group or the owner's chat; `info/ContactInfoScreenTest.kt` `voice` (calls `ChatId(person)`); `calls/list/CallsScreenTest.kt` `rowButton`; `chats/newchat/NewChatScreenTest.kt` `callMode`; `data/calls/CallableTest.kt` |
| AC-2, AC-4, AC-5 | `calls/call/CallViewModelTest.kt` on `FakeCallRepository` and `FakeCallAudioState`: each phase to its line (`Incoming` included), the timer on the clock, `OnHold`, each end, a note, mute; `calls/window/CallActivityTest.kt` `recreate` (`ActivityScenario.recreate()` keeps the sheet); `calls/call/CallWordsTest.kt` (0:07, 12:34, 1:02:03); screenshots |
| AC-3 | `shell/CallStarterTest.kt`: microphone granted, refused (with `expectReturn`), then each `PlaceResult` to its notice; two quick taps place one call; `data/calls/CallNoticesTest.kt`: a refusal kept until `take()`, after `MainActivity` is gone |
| AC-6 | `calls/call/CallViewModelTest.kt` `routes` (toggle, sheet, none; the sheet closes when `control` stops being `Sheet`, stays open for wired and speaker); `calls/call/AudioSheetTest.kt` (radio rows, the current one ticked, a tap requests and closes); `service/calls/TelecomCallAudioTest.kt`; hands-on (volume keys too) |
| AC-7 | `calls/window/CallActivityTest.kt`: minimize and back with the keyguard locked finish; unlocked start ZapFast's launch intent; the task leaves Recents; `shell/ReturnBarTest.kt` (`:app`): shown while live, its words, a tap starts the window, hidden while ringing, in picture in picture and while covered; hands-on for the notification and the status bar chip |
| AC-10, AC-11 | `calls/window/CallHostTest.kt`: an incoming session shows the ringing screen, answered shows the call screen, `callScreenShown` true only with the call screen, a call-back gets a new view model; `calls/ringing/RingingViewModelTest.kt`: Answer granted and refused, Decline; `calls/window/CallActivityTest.kt` `answerExtra` (`onCreate`, `onNewIntent`, not again after recreate; a call-back
after an unused request is not answered), `backWhileRinging`, `appLockNotAsked`; `service/calls/ServiceCallIntentsTest.kt`: the three intents distinct; `notify/CallNotificationsTest.kt`
`answerWithoutMic` (granted uses the service action, not granted the window); `service/calls/CallsStarterTest.kt` `inFrontStartsTheWindow`, `callBackStartsAgain`; hands-on for the lock screen and heads-up |
| AC-12 | `calls/ringing/RingingViewModelTest.kt`: each preset awaits `reply` and closes on true, stays on false; Write your own with text and blank; the call stopping while writing keeps the field and "Call ended"; `data/calls/ActivityUnlockGateTest.kt` (keyguard dismissed, cancelled, error, no activity; app lock passed and refused); `data/security/BiometricAuthenticatorTest.kt` `twoActivities` (attach main, attach call, detach call: the main activity prompts; with the call window stopped, the main one prompts) |
| AC-9 | `data/calls/MobileCallWarningTest.kt` (case-insensitive match, false outside a mobile call); `data/calls/MobileCallTest.kt` (mode changes); hands-on fills the list |
| AC-16 | `calls/call/CallScreenTest.kt` `locked`, `calls/ringing/RingingScreenTest.kt` `locked`: "Locked chat" and `lock`, no photo |
| AC-17 | `chats/ChatsViewModelTest.kt`: the calls sheet opens in a later opening than item 16's, never the same one, once; not when not installed (flag still written); not while not on top or a route is pending; its buttons call `expectReturn`; `data/notify/CallAppAskStoreTest.kt` |
| AC-18 | `calls/list/CallsViewModelTest.kt`: filters, the reset on opening, kept on return from contact info (the same
`openings` handled once), the null first answer; `calls/list/CallRowTextTest.kt`: every span and length in 12- and 24-hour settings, the spoken row; screenshots |
| AC-19 | `calls/list/CallsScreenTest.kt`: a 1:1 row opens contact info, a group row its chat, the long-press dialog's Delete calls `delete`, Cancel does nothing |
| AC-20 | `chats/newchat/NewChatScreenTest.kt` `callMode`: the title, no top rows, a row and its button call `onCall` then go back |
| AC-22 | `calls/list/CallsViewModelTest.kt` `card` on `FakeFullScreenAccess` (hidden on resume after allowing; `expectReturn` before the setting); `data/calls/FullScreenAccessTest.kt` (API 33 and 34, the fallback); hands-on on Android 14 |
| AC-24 | `shell/MainShellTest.kt` `callsBadge`: 0 none, 7 "7", 120 "99+"; opening the tab calls `callsOpened` on both |
| AC-29 | `calls/call/CallScreenTest.kt` and `calls/ringing/RingingScreenTest.kt`: spoken labels, the live region's words; `ds/expressive/CallControlsTest.kt`: haptics; `calls/window/CallActivityTest.kt` `appLockNotAsked` (the screens show with app lock on; ZapFast's other screens ask); TalkBack check on the phone |
| Privacy row | `settings/privacy/PrivacyScreenTest.kt` `callsRow` (item 23's test): the row, its subtitle, its choice screen, the failure words |
| Microphone | `ds/component/MicRequestTest.kt`: granted answers at once; asked calls `onBeforeAsk`, then the result |
| Starting | `service/calls/CallsStarterTest.kt`: the order, a second `start()` does nothing, a session starts the service |
| Ways in | item 16's `shell/NotificationRouteTest.kt` (`:app`): `open/calls` gives `[ChatsKey, CallsKey]` and raises `openings`; `open/locked` item 23's folder; `data/link/LinkRouterTest.kt` `showCalls`; `shell/MainShellTest.kt` `coverAfterCallWindow` (app lock still unlocks after the call window closed) |
| Manifest | item 15's `MergedManifestTest` (`:app`): `MANAGE_OWN_CALLS`, `FOREGROUND_SERVICE_PHONE_CALL`, `FOREGROUND_SERVICE_MICROPHONE`, `USE_FULL_SCREEN_INTENT`, `WAKE_LOCK`, `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `CallService` with both types, `CallActivity`'s attributes; `calls/window/CallWindowNameTest.kt` |
| Hands-on (AC-6 to AC-11, AC-21, AC-27) | on both phones, only with the test contact chat named for the run, the person told beforehand: place; ring locked and unlocked; answer from the notification in the background, and from the lock screen with the microphone not granted; decline; each quick reply from the lock screen; mute; each route and the volume keys; the ear; hold with a mobile call for 5 minutes; a ZapFast call during a mobile call (fills `MobileCallWarning`); answered and declined elsewhere with the primary phone; the echo check (fills `EchoOverrides`); the screen recordings; logcat for AC-28 |

#### Rejected alternatives (part 2)

- **The call screen as a key in `MainActivity`'s shell** (DESIGN §10's `InCallKey`): item 23's cover would hide it,
  and showing it over the lock screen would show `MainActivity` there too (part 2 question 1).
- **A separate `IncomingCallActivity` and an in-shell call screen:** two hosts for one call and a hand-over at Answer;
  one window does both.
- **A `:service` or `:feature:calls` dependency on the activity it starts:** TRD §6.2 rule 1, and a module cycle;
  `CallWindow` names the class instead.
- **The call notices in each screen's own snackbar host:** the screen that placed the call is stopped under the call
  window when a refusal arrives (part 2 question 2).
- **DESIGN's floating ongoing card above the nav bar for the call:** the owner chose a bar at the top (spec question
  3), and the card is hidden on screens with no nav bar (part 2 question 3).
- **`TelecomManager.isInCall()` for the warning:** it needs the phone-state permission the spec rules out (part 2
  question 5).
- **Answering from the notification through the service without the microphone:** a service cannot ask, and Android
  forbids starting an activity from a service started by a notification's action.
- **A `destination` extra for the Calls tab and the locked folder:** a second way in beside item 16's `zapfast-notify`
  addresses.
- **Resetting the Calls filter on every resume:** coming back from contact info would lose the Missed view.

### Document edits

In `feature/calls-data` (plan question 4):
- **PRD F-CAL-8:** "answered elsewhere" comes from the core's call outcomes on `Call`, not `PhoneOnlyCall`, which is
  the phone-only path.
- **TRD §5:** the call audio functions are `call_push_mic`, `call_pull_speaker`, `call_speaker_played` and
  `call_set_effects`, with frames as little-endian bytes, plus `call_next_generation`; the 1 ms rule holds because the
  core processes on its own thread.
- **TRD §7.10:** the full-screen check is the Calls tab's card, not onboarding; no `CallStateMachine` (the core's
  phases are the state machine); the audio mode is Telecom's; `CallService` starts at answer when Android refuses it
  while ringing.
- **Spec AC-4:** swap the two bracketed labels, so `Stalled` is "No sound is arriving" and `Silent` is "audio isn't
  getting through", as the spec's own words and the core say.

### Rejected alternatives

- **Matching the core's English error texts in the bridge:** no fork change for refusals, but a change of words in the
  core would quietly show the core's text again (plan question 1).
- **A Kotlin call state machine apart from the core's phases** (TRD §7.10's `CallStateMachine`): the core's phases
  already are one; `CallRepository` follows them.
- **Processing the microphone on the app's thread inside `call_push_mic`:** breaks TRD §5's 1 ms rule; the seam's
  own thread does it.
- **`Vec<i16>` frames across the bridge:** UniFFI boxes every sample as a `Short` on the audio threads.
- **App-numbered generations:** they could collide with the core's for incoming calls; the core's counter numbers
  both.
- **A `StateFlow` for call updates:** a quick end then a new call would overwrite the end before it is seen.
- **Passing the core a play-out clock** in place of a delay: the canceller takes a delay hint, and `AudioTrack`'s
  timestamp gives one directly.
- **Setting the audio mode in the engine:** Telecom does it for a self-managed call; two owners would fight.
- **Route and effect types in `:core:data`:** `:core:media` cannot depend on `:core:data` (item 13).
- **Call notifications through item 16's poster:** its cap, summary and per-chat merge are for messages.
- **Keeping deletions by message id:** see spec question 10.

## Questions for the owner

1. **The core's refusals.** When the core won't place a call (blocked, already on a call, not one to one, not
   connected), it sends English error text today. Add a typed "call refused" event to the second fork pull request,
   so ZapFast shows its own short message at the bottom of the screen and never the core's text? Recommendation:
   yes; matching the core's words would break quietly if they change.
   **Answer (owner, 2026-12-24):** yes, as recommended.
2. **Silenced unknown callers.** The spec assumed their calls ring only on your primary phone. The core keeps no copy
   of your Calls privacy setting and WhatsApp's offer doesn't say a caller is silenced, and the hands-on rule allows
   only the test contact, who is saved, so this can't be checked. Recommendation: build nothing special and record it
   as a limit: if WhatsApp ever sends a silenced caller's call to this phone, it rings here.
   **Answer (owner, 2026-12-24):** yes, as recommended.
3. **Two notes at once on the call screen** (say you're muted and their audio drops): which shows? Recommendation:
   the newest note shows, and when it goes the one still standing shows again.
   **Answer (owner, 2026-12-24):** yes, as recommended.
4. **The PRD and TRD corrections the spec left to this plan** (the PRD says "answered elsewhere" comes from the
   phone-only notice, but it comes from the normal call update; the TRD's full-screen check, audio function names and
   service start are out of date). Recommendation: the build session makes them in the build's data pull request, as
   listed under "Document edits"; DESIGN §11's lines go in part 2's `DESIGN:` pull request.
   **Answer (owner, 2026-12-24):** yes, as recommended.
5. **EGM review of this plan** (a second opinion from fresh reviewers who haven't seen our work; the review tool is
   added to this session only): run it before you agree the plan? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes, as recommended.
6. **Missed group calls.** A group call that rang on your primary phone and was missed gets a missed-call
   notification, but ZapFast can't place group calls until item 31, so "Call back" can't work. Recommendation: the
   notification has only "Message" for a group.
   **Answer (owner, 2026-12-24):** yes, as recommended.
7. **A call that can't start on this phone.** If another app holds the microphone or speaker, or the core never
   answers (it can hold calls back for a moment after linking), the call would sit at "Calling…". Recommendation:
   end it with "Couldn't connect", at once for the microphone or speaker and after 15 seconds for no answer from
   the core.
   **Answer (owner, 2026-12-24):** yes, as recommended.

### Part 2 questions

Each answer is the recommendation, taken under the owner's rule of 2026-12-25 ("continue working autonomously and
proceed as per your recommendations and suggestions on all questions").

1. **Where the call screens live.** DESIGN puts the call screen inside ZapFast's main window and the ringing screen in
   its own window. Item 23's app lock covers the main window, so a call there would wait behind the lock, and showing
   it over the lock screen would show the main window there too. Recommendation: one call window, `CallActivity`, in
   its own task, for both screens, shown over the lock screen and outside app lock; minimize goes to the lock screen
   when the phone is locked and to ZapFast otherwise. Item 26 adds video to the same window.
   **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.
2. **Where placing a call lives.** Four places have a call button (the conversation, contact info, the Calls tab, New
   call), each in its own module. Recommendation: one starter in the shell, passed to each as `onCall`, which asks for
   the microphone, places the call and shows the short messages; refusals that arrive after the call window opened
   show once ZapFast is in front again.
   **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.
3. **The "Return to call" bar.** You chose a bar at the top (spec question 3); DESIGN has a floating card above the
   nav bar for an active call. Recommendation: a full-width bar at the top of the main window that pushes every
   screen down by its height, on every screen with or without a nav bar; the `DESIGN:` pull request records it and
   takes the call out of the floating card's uses.
   **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.
4. **Who adds "Who can call me".** The spec says item 23 adds the row; item 23's plan part 2 leaves its Calls section
   to this part. Recommendation: this part adds the row to item 23's Privacy screen, using item 23's choice screen
   with Everyone and "Silence unknown callers".
   **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.
5. **How ZapFast knows you're in a mobile call** for "Answering ends your mobile call". Android's direct check needs
   the phone-state permission, which the spec rules out. Recommendation: read the phone's audio mode, which shows a
   mobile call without a permission; another app's internet call doesn't show, so the line shows only for mobile
   calls, which is all it is for.
   **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.
6. **DESIGN changes** (the call window, the bar, the call screen without the add-person, camera and more buttons,
   the four quick replies, the Calls tab's call-only button). Recommendation: one `DESIGN:` pull request, merged
   before this part is built, as items 16 to 19 did.
   **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.
7. **A wired headset's icon.** The vendored icons have none. Recommendation: add `headphones` to the icon list, so the
   icon count moves up by one from `main`'s count at build time.
   **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.
8. **Items 21 and 23's part 2s are still drafts.** Recommendation: before building, check this part against each as
   merged and correct any name here first; what each screen does stays the same.
   **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.
9. **EGM review of part 2:** run it, and a second round on the fixes, before the plan is agreed? Recommendation: yes.
   **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.
10. **App lock's prompt with two activities.** Item 23's `BiometricAuthenticator` holds one activity, so closing the
    call window would leave ZapFast's own lock with nothing to prompt from. Recommendation: this part changes it to
    keep each attached activity and prompt from the most recent one that is started.
    **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.
11. **Quick replies and the unlock.** Part 1's `QuickReplies.reply` gives no answer back, so the ringing screen can't
    tell whether to close. Recommendation: it returns whether the unlock passed; the send itself is unchanged.
    **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.
12. **How the Calls tab and the locked folder open from a notification.** Part 1 used an extra on the launch intent.
    Recommendation: item 16's `zapfast-notify` addresses (`open/calls`, and item 23's `open/locked`), so every
    notification opens ZapFast one way.
    **Answer (owner, 2026-12-25; the owner asked for every open suggestion to be taken):** yes, as recommended.

## Decided while building

None.
