# Plan: voice notes

**Status:** Building (part 1 agreed: owner, 2026-12-22; part 2, the screens, agreed: owner, 2026-12-26)
**Triage:** [TR-056](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/voice-bridge`, then
`feature/voice-engine`, from `main`; part 2 on `feature/voice-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 3 blocker, 22 major, 33 nit; 55 fixed, 0 contested, 0 escalated, 3 declined; part 2, plan 2026-12-26: 10 blocker, 49 major, 34 nit;
90 fixed, 0 contested, 2 escalated (answered: P2-4, P2-5), 1 declined; repeat round: 0 blocker, 10 major, 16 nit, all fixed

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

As for item 13 ([plan 028](../028-media-send/plan.md), "Two parts"), this plan holds now only what overhaul step 3a
([TR-052](../../triage.md), change 025, the conversation and composer) and step 3b (the chat list and the shell,
with the nav bar) do not touch; the screens are added once those steps merge (CLAUDE.md, the cycle, rule 10).

- **Part 1, this plan:** the voice addendum to item 13's fork change, the bridge, the model types, the download
  rules, the voice engine in `core:media` (player, focus, earpiece, media session service, microphone and WAV
  files), the voice rules in `core:data` (one sound at a time, the run, played, speed, the recorder, unsent voice
  notes), voice notes in item 13's upload queue, the small feature edits that keep today's bubbles drawing, and the
  logging rules.
- **Part 2, added to this plan after steps 3a and 3b merge:** the bubbles, the mic and the recording panel, the
  upload bubbles of voice notes, the player card, the wiring of the inline video into "one sound at a time", and
  their screenshots. The section "Part 2" below lists what it will hold; the plan goes back to the owner for
  agreement then.
- **When building starts:** nothing is built in this environment. Building starts in the owner's own Claude Code
  session once the UI overhaul (steps 2b, 3a and 3b) is done and item 13's part 1 has merged (owner, 2026-12-22,
  on item 13's plan question 4: "Nothing to be built in this environment. It waits until the UI overhaul is
  done."). Part 1 builds on item 13's upload queue and its outcome events, so it follows item 13's part 1.

### Fork requirements

Today the app cannot tell which voice note failed. A failed upload reaches it only as `Command::Sent { id: "" }`
turned into a general `Event::Error`, a refusal as `SendRefused` with `Unsent::Voice` (which the bridge does not map,
`map.rs` 450), and the read-only check as a bare `Event::Error`. With the primary phone sending too, a new own voice
message cannot be matched to the app's send. So the fork change is needed (spec question 6).

It is one more commit, with its own tests, in item 13's fork pull request on `Mrunal-Shah7/zapfast`, branch
`android-core` (plan 028, "Fork requirements"), made by the owner from their computer. If that pull request has
already merged, it is a second fork pull request in the same form (owner, 2026-12-22, plan question 2). It builds on
item 13's `UploadOutcome`, `UploadResult`, `UploadFailure { Refused(Refusal), Unreadable, Network, Other }`,
`Command::UploadFailed`, `upload_callers`, `store_upload_row` and `UploadError`. Desktop voice sends keep their
meaning: `SendRefused` with `Unsent::Voice`, `Event::Error` and every existing core test stay as they are. Line
numbers are those of `android-core` at `f3e6f0b`; paths are in `core/zapfast/src/`.

1. **The caller on the command:** `Command::SendVoice { chat, samples, quoting }` (backend.rs 549) gains
   `caller: Option<String>`.
   - Constructions pass `caller: None`: `app.rs` 11412 and 11441, the test at `app.rs` 22847, the test at
     `worker.rs` 25503.
   - Patterns that name every field gain `caller` (or `..`): `worker.rs` 8715 (passes it to `send_voice`),
     `worker/blocking.rs` 185 (the `refuse_blocked` arm), `demo/tour/session.rs` 266. The patterns that already end
     in `..` (`app.rs` 22871, 22945, 23022, 23351, 23369; `demo.rs` 12542, 12557, 12584) need no edit.
   - `app.rs` and the demo build only with the `desktop` feature, so the fork pull request runs `cargo clippy` and
     `cargo test` for both feature sets, as item 13's does.
2. **Refusals for a caller** report `Event::UploadOutcome { caller, chat, result: Failed(Refused(_)) }` instead of
   `SendRefused` or `Event::Error`. `SendVoice` is already in the `destination` match (worker.rs 7573), so both
   checks run for it:
   - the blocked check (`refuse_blocked`, worker/blocking.rs 126, its voice arm at 185), as `Refusal::Blocked`;
   - the read-only check in `handle_command` (worker.rs 7600-7627), as `Refusal::ReadOnly`; while `privacy_ready` is
     false, a voice send with a caller is refused as `Offline`, as item 13's requirement 5 does for uploads;
   - in `send_voice` (worker.rs 12314): the quote failure (12320-12326) as `Refusal::QuoteUnavailable`, and no
     connected client (12327-12330) as `Refusal::Offline`.
3. **The task's errors for a caller:** `prepare_voice` (worker.rs 14165) returns `Result<Prepared, UploadError>`:
   the `client.upload` error (14174-14177) is `UploadError::Network`, the rest `UploadError::Other`. Its one caller
   (12348) turns it back into today's `String` with `to_string()` when there is no caller. For a caller, the spawned
   task sends `Command::UploadFailed { caller, chat, result }`:
   - no samples, or any sample not finite, is `Failed(Unreadable)`, checked before `normalize`;
   - `UploadError::Network` is `Failed(Network)`;
   - every other error (the blocking task, encoding, `file_outbound`) is `Failed(Other)`.
   Without a caller, today's `Command::Sent { id: "" }` with today's text stays.
4. **Stored and sent:** `Command::Outbound { chat, row, raw, turn }` (backend.rs 1135) gains
   `caller: Option<String>`; the voice task (worker.rs 12355) passes its caller, every other construction (worker.rs
   12185, 12294, 12438, 12499; `worker/stickers.rs` 1096) passes `None`, and the arm at worker.rs 8048 passes it to
   `outbound` (12518). `outbound` uses `caller.or(turn's caller)` (item 13's requirement 6), so for a voice note with
   a caller: no client or no JID (12535-12537) reports `Failed(Refused(Offline))`, a decode failure (12539-12541)
   `Failed(Other)`, and otherwise `store_upload_row` reports `Stored { id }` before the row and records
   `upload_callers`. `Command::Sent` then reports `Sent { id }`, or deletes the row and reports `Failed(Network)`, as
   item 13's requirement 7 says.
5. **No progress and no cancel:** a voice upload sends no `UploadProgress` and has no gate; once sent to the core it
   ends in `Sent` or `Failed`.
6. **Nothing private crosses or is logged:** no outcome carries text; the new code adds no `log::` line with samples,
   a JID or a quote.
7. **Core tests** (worker.rs, beside item 13's upload tests), each asserting exactly one final outcome. The test
   worker has no connected client, so only the refusals run end to end; the rest call item 13's seams:
   - `a_voice_send_refused_for_each_reason_reports_one_failure` (end to end): blocked, read-only, privacy not ready
     (as `Offline`), offline, quote gone; no `SendRefused`, no `Event::Error`;
   - `a_stored_voice_note_reports_stored_before_its_row`: `outbound` with a caller and a voice row reaches
     `store_upload_row`; the row is a voice note with `voice_note: true`, its waveform and seconds;
   - `a_voice_task_error_maps_to_its_failure`: the task's mapping for `UploadError::Network`, `UploadError::Other`
     and empty, `NaN` and partly infinite samples;
   - `voice_sends_without_a_caller_are_unchanged`: the desktop's refusal and error paths as today.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`voice_file.rs`, new:** `pub(crate) fn read(path: &Path) -> Result<Vec<f32>, WavError>` for the app's own
  recordings: a RIFF `WAVE` file whose `fmt ` chunk says format 3 (IEEE float), one channel, 48,000 Hz, 32 bits; it
  skips other chunks up to `data` and reads the samples to the end of the file, whatever size the header gives (a
  recording cut short by a kill has a stale size), dropping a last partial sample. It refuses more than
  `15 × 60 × 48,000 + 48,000` samples. `WavError { NotWav, Unsupported, TooLong, Io }` carries no path. No new crate.
- **`core.rs`:** `ZapCore::send_voice_file(&self, caller: String, chat: String, path: String, quote_id:
  Option<String>) -> Result<(), FfiError>`, exported. It reads the file with `voice_file::read` on the calling
  thread, then sends `Command::SendVoice { caller: Some(caller), chat, samples, quoting }` (`quote_id` becomes
  `ReplyTarget { id, chat: None }`, as `SendText` does). A read error returns `FfiError::Invalid { reason: "The
  recording could not be read" }`, with no path, and sends nothing.
- **`api.rs`, content:**
  - `FfiMediaKind` (368) gains `Voice` and `Audio`;
  - `FfiContent::Media` gains `waveform: Vec<u8>` (empty but for voice notes) and `played: bool` (the message's
    status is `Delivery::Played`; incoming and own alike). Its hand-written `Debug` (487) already ends in `..`, so
    neither field is printed;
  - `FfiReceipt` (612) is unchanged: `Played` still reads as `Read` everywhere else (chats.rs 77).
- **`api.rs`, chat:** `FfiChat` (543) gains `voice_speed: FfiVoiceSpeed`, `enum FfiVoiceSpeed { Normal,
  OneAndHalf, Double }` (an enum, since `FfiChat` derives `Eq`); its hand-written `Debug` (627) prints the speed.
- **`api.rs`, commands:** `FfiCommand::MarkPlayed { chat: String, message: String, sender: String }` and
  `FfiCommand::SetChatVoiceSpeed { chat: String, speed: FfiVoiceSpeed }`. Their `Debug` arms print the variant and
  the speed only.
- **`messages.rs`:** `content()` passes the message's status to `media()` (78-80). `Content::Audio { media, seconds,
  voice_note, waveform }` maps there to `FfiContent::Media` with kind `Voice` when `voice_note`, else `Audio`;
  `seconds`, `waveform` (as sent, 64 bytes or empty), the media's size, MIME type and path; no file name (the core
  keeps none for audio). It no longer maps to `FfiContent::Labelled` (129); `kind_of` (222-225) is unchanged, so chat
  previews still say "Voice message" and "Audio".
- **`chats.rs`:** `voice_speed` from `Chat.voice_speed`: within 0.01 of 1.5 is `OneAndHalf`, of 2.0 is `Double`,
  anything else or none is `Normal`.
- **`map.rs`:** `command()` maps `MarkPlayed` to `Command::MarkPlayed { chat, message, sender, receipts: true }` (the
  core then follows the account's setting, as for read receipts, spec 016) and `SetChatVoiceSpeed` to `speed: None`
  for `Normal`, `Some(1.5)` and `Some(2.0)`. `exposed()` (89-105) lists `SendVoice`, `MarkPlayed` and
  `SetChatVoiceSpeed` as exposed, moved from the unexposed list (161, 174, 187). `SendRefused` with `Unsent::Voice`
  is still not mapped.
- **`lib.rs`:** declares `mod voice_file` and adds `FfiVoiceSpeed` to `pub use api::{…}` (17-22).
- **Tests (`tests.rs`):** `voice_commands_are_exposed_and_map`, `voice_and_audio_content_maps` (kind, waveform,
  seconds, played from `Delivery::Played`), `voice_speed_maps_both_ways`, `debug_hides_voice_fields`; the existing
  assertion that a voice note is `Labelled(VoiceMessage)` (885-893) becomes `Media` with kind `Voice`; the tests that
  list every exposed command gain the three. In `voice_file.rs`: `reads_a_recording`,
  `reads_a_recording_with_a_stale_size`, `refuses_other_formats`, `refuses_a_recording_too_long`.

### Files that change

Part 1 only. Paths under `android/` are abbreviated: `model/` stands for
`core/model/src/main/kotlin/com/xenostar/zapfast/core/model/`, and `bridge/`, `data/`, `media/` and `testing/` for the
same path in their own modules.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of "Fork requirements" (with item 13's, if together) |
| `rust/zapfast-ffi/src/voice_file.rs` | new: "Bridge contract" |
| `rust/zapfast-ffi/src/api.rs`, `core.rs`, `map.rs`, `messages.rs`, `chats.rs`, `lib.rs`, `tests.rs` | edited: "Bridge contract" |
| `model/Media.kt` | edited: `MediaKind` gains `Voice` and `Audio`; `VoiceFacts(waveform: ByteArray, played: Boolean)` with `equals` and `hashCode` over the bytes, `levels(): List<Float>` (each byte over 100) and a `toString` that prints only `played` |
| `model/Message.kt` | edited: `MessageContent.Media` gains `voice: VoiceFacts? = null` (set for `Voice`) |
| `model/ChatSummary.kt` | edited: `ChatSummary` gains `voiceSpeed: VoiceSpeed = VoiceSpeed.Normal`; `enum class VoiceSpeed(val factor: Float) { Normal(1f), OneAndHalf(1.5f), Twice(2f) }` with `fun next(): VoiceSpeed` going Normal, OneAndHalf, Twice, Normal |
| `model/Upload.kt` | edited (item 13's file): `UploadKind` gains `Voice`; `PendingUpload` gains `voice: VoiceFacts?` and `draft: VoiceDraftId?`; `UploadFailure` gains `Interrupted` ("Not sent" after ZapFast stopped) |
| `model/Voice.kt` | new: "Model types" below |
| `model/Initials.kt` | new: `initialsOf(name)`, moved from `ShapeAvatar.kt` (157) unchanged and made public, so the notification can use it |
| `core/designsystem/…/component/ShapeAvatar.kt`, `InitialsTest.kt` | edited: use and test `initialsOf` from `core:model`; the test moves to `core/model/src/test/…/model/InitialsTest.kt` |
| `bridge/MediaMappers.kt`, `ConversationMappers.kt`, `RealCoreBridge.kt` | edited: "The bridge in Kotlin" below; `FfiChat.toModel` (RealCoreBridge.kt 367) reads `voiceSpeed` |
| `bridge/CoreBridge.kt`, `CoreLauncher.kt` | edited: "The bridge in Kotlin" |
| `core/bridge/src/test/…/RealCoreBridgeTest.kt`, `src/androidTest/…/StopTest.kt` | edited: their `CoreHandle` fakes gain `sendVoiceFile` |
| `data/media/AutoDownload.kt` | edited: on `Metered`, `Voice` is allowed too; `Audio` follows `Unmetered` only (spec "Automatic downloads") |
| `data/media/MediaRepository.kt` | edited: `suspend fun fetch(key: MediaKey, background: Boolean): String?` (see "Downloads for playback") |
| `data/ConversationRepository.kt` | edited: `markPlayed(chat, message, sender)` and `setVoiceSpeed(chat, speed)` send the bridge's commands |
| `data/upload/UploadQueue.kt` | edited (item 13's file): "Voice notes in the queue" |
| `data/voice/AppSound.kt`, `VoicePlayer.kt`, `VoiceRun.kt`, `VoiceRecorder.kt`, `VoiceDrafts.kt`, `VoiceModule.kt` | new: "The voice rules" and "Unsent voice notes" |
| `media/voice/AudioOut.kt`, `ExoAudioOut.kt`, `SoundFocus.kt`, `EarpieceRouter.kt`, `PcmSource.kt`, `MicPcmSource.kt`, `WavFile.kt`, `InitialsBitmap.kt`, `VoicePlaybackService.kt` | new: "The voice engine" |
| `media/MediaModule.kt` | edited (item 13's file): binds `AudioOut`, `SoundFocus`, `PcmSource` |
| `core/media/build.gradle.kts` | edited (item 13's file): `androidx-media3-exoplayer`, `androidx-media3-session` |
| `core/media/src/main/AndroidManifest.xml` | new: `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`; `VoicePlaybackService` with `android:foregroundServiceType="mediaPlayback"`, `exported="true"` and the intent filter `androidx.media3.session.MediaSessionService` |
| `core/media/src/androidTest/AndroidManifest.xml` | new: removes `VoicePlaybackService` with `tools:node="remove"` (CLAUDE.md: a Hilt service is not started in a module's device tests) |
| `gradle/libs.versions.toml` | edited: `androidx-media3-session` (version `media3`, 1.11.1) |
| `feature/conversation/…/BubbleContent.kt`, `MediaSpoken.kt`; `feature/mediaviewer/…/ViewerViewModel.kt`; `feature/conversation/src/main/res/values/strings.xml` | edited: "Keeping today's bubbles" |
| `testing/FakeCoreBridge.kt`, `FakeConversationRepository.kt`, `FakeMediaRepository.kt`, `FakeUploadRepository.kt` | edited: record `sendVoice`, `markPlayed`, `setVoiceSpeed`, `fetch` and `sendVoice` on the queue; `voiceResult` and `fetchResult` decide what they return |
| `testing/FakeAudioOut.kt`, `FakePcmSource.kt`, `FakeSoundFocus.kt`, `FakeVoiceDrafts.kt` | new: fakes for the engine's interfaces and the drafts |
| tests | new and edited: see "Proof" |
| `TRD.md` | §7.1's manifest adds `FOREGROUND_SERVICE_MEDIA_PLAYBACK` and the service; §8.6 reads 28 bars; §7.5's waveform of notes sent without one reads "even bars" (spec "Concerns"; the owner agreed, plan question 1); T-10, §5.1 (260) and §7.5 give `send_voice_file(caller, chat, path, quote_id)` and `filesDir/voice/outgoing/` (see "Unsent voice notes") |
| `CLAUDE.md` | edited: the test counts in "Commands" |
| `docs/system-review/04-media-voice-and-expressions.md`, `03-conversation-and-messaging.md`, `10-platform.md` | edited: how voice notes work, the new files, the fork change; the planned-changes rows |

Migrations: none. Unsent voice notes are new files; nothing old is read.

### Model types (`model/Voice.kt`)

`core:model` is plain Kotlin.
- `VoiceDraftId`: a value class over a UUID string.
- `object OpenChat { const val EXTRA_CHAT = "com.xenostar.zapfast.OPEN_CHAT"; const val EXTRA_MESSAGE =
  "com.xenostar.zapfast.OPEN_MESSAGE" }`: the contract the notification's intent carries; part 2 makes the shell open
  the chat at that message.
- `object Waveform`:
  - `fromLevels(levels: FloatArray): ByteArray`: the 64 bars of a recording from its 50 ms levels (each the RMS of
    its block). With 64 levels or more, bar `i` is the RMS of levels `i × n / 64` up to `(i + 1) × n / 64`
    (at least one); with fewer, bar `i` is level `i × n / 64`. Then each bar is divided by the loudest and scaled to
    0 to 100, as the core's `voice::waveform` does from samples; all silent gives 64 zeros; no levels gives an empty
    array.
  - `fromSamples(samples: FloatArray, count: Int): ByteArray`: the same rule over 64 slices of the samples, for a
    restored recording read in blocks.
  - The bubble's 28 bars come from `WaveformSeekBar`'s existing `resampleTo28` over `VoiceFacts.levels()`; part 2
    passes 28 bars at 0.15 for an empty waveform ("even bars").

### The bridge in Kotlin

- **`CoreBridge`:** `suspend fun sendVoice(caller: UploadId, chat: ChatId, path: String, quoteId: String?):
  VoiceSendResult` with `enum VoiceSendResult { Sent, Unreadable, NotRunning }` (`Sent` means handed to the core;
  the outcome comes as item 13's `UploadEvent`); `fun markPlayed(chat: ChatId, message: String, sender: String)`;
  `fun setVoiceSpeed(chat: ChatId, speed: VoiceSpeed)`.
- **`RealCoreBridge`:** `sendVoice` runs on the caller's dispatcher (the queue's `@UploadDispatcher`). With no
  running core it returns `NotRunning`; otherwise it calls `CoreHandle.sendVoiceFile`, and `FfiException.Invalid` is
  `Unreadable`, any other `FfiException` `NotRunning`; no exception text is kept. The other two send the commands.
- **`CoreLauncher.kt`:** `CoreHandle.sendVoiceFile(caller, chat, path, quoteId)`, forwarded by `ZapCoreHandle`.
- **Mappers:** `FfiMediaKind.VOICE` and `AUDIO` to `MediaKind.Voice` and `Audio`; `voice = VoiceFacts(waveform,
  played)` for `Voice`; `FfiVoiceSpeed` both ways (`DOUBLE` is `VoiceSpeed.Twice`).

### Downloads for playback (`MediaRepository.fetch`)

`download(key, manual)` and its feature callers stay as they are. `fetch(key, background)` is for the player:
- On `@MediaDispatcher` (the repository's own), it reads the network kind. With `background` true, `Roaming`,
  `Restricted` (Data Saver) and `None` return `null` at once (spec "Following on"); with `background` false only
  `None` does.
- It subscribes to `saved` and `states` before calling `start(key, manual = true)`, then returns the path of the
  first `saved` pair for that key, or `null` at the first `DownloadState.Failed` for it.
- A note already downloaded never reaches `fetch`: the player uses the message's path.

### The voice engine (`core:media`, package `voice`)

What touches Android's audio, sensors and services; it knows nothing of chats or messages (TRD §3, §6.2: `core:media`
owns the player pool and the voice recorder). `ExoAudioOut`, `AndroidSoundFocus`, `EarpieceRouter` and
`MicPcmSource` are `@Singleton` and run on the main thread unless named.

- **`AudioOut`** (interface; `ExoAudioOut`): one `ExoPlayer` for the app, built with `handleAudioFocus = false`
  (`SoundFocus` decides), `USAGE_MEDIA` and `CONTENT_TYPE_SPEECH`.
  - `load(path: String, nowPlaying: NowPlaying, next: Boolean)` sets the item (or, with `next`, adds it after the
    current one), with `NowPlaying(title: String, subtitle: String, initials: String?, tone: Int, chat: String,
    messageId: String)` as its `MediaMetadata` and extras; `play()`, `pause()`, `seekTo(ms)`, `stop()`,
    `setSpeed(factor)` (`PlaybackParameters(factor)`, pitch kept), `setEarpiece(on)`.
  - `val events: StateFlow<OutState>`: `OutState(playing, positionMs, durationMs, ended, itemIndex)`, the position
    read every 50 ms while playing.
  - **The service (B2):** before its first `play()`, `ExoAudioOut` builds a `MediaController` with
    `SessionToken(context, ComponentName(context, VoicePlaybackService::class.java))` and waits for it to connect.
    Every playback starts from a tap with ZapFast in front, so the bind and the start are allowed; Media3's
    `MediaSessionService` then keeps itself in the foreground while the player plays, and the note goes on when the
    owner leaves ZapFast or the chat (spec question 2). The controller is released when playback stops.
- **`VoicePlaybackService`:** `@AndroidEntryPoint`, a `MediaSessionService` holding one `MediaSession` over
  `ExoAudioOut`'s player, added in `onCreate`.
  - The notification: Media3's default provider, with public visibility (spec question 11: the lock screen shows
    the chat's name and picture), a custom close `CommandButton` (`SessionCommand("zapfast.close")`) beside play and
    pause, and the artwork: `InitialsBitmap.draw(initials, tone)` until the core gives the app avatars (owner,
    2026-12-22, plan question 3).
  - Its session activity: `PendingIntent.getActivity` with the app's launch intent
    (`packageManager.getLaunchIntentForPackage`) and the `OpenChat` extras, `FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT`,
    request code the message id's `hashCode()`.
  - Close, a swipe of the paused notification and `onTaskRemoved` stop the player and call `stopSelf()`; the note or
    the run ending does the same.
  - `MediaSessionService.Listener.onForegroundServiceStartNotAllowedException` stops the player: a note never plays
    on with no notification.
- **`InitialsBitmap.draw(initials: String?, tone: Int): Bitmap`:** 256 px, a circle in the tone's background with the
  initials in its foreground (Roboto medium, 96 px), or the person icon with none. The six tones follow
  `ShapeAvatar`'s order (tn1 to tn6, DESIGN §3.1), taken from the system's dynamic colours since a notification has
  no theme: `system_accent1_100` on `system_accent1_900`, `system_accent2_100` on `system_accent2_900`,
  `system_accent3_100` on `system_accent3_900`, `system_neutral1_100` on `system_neutral1_900`, `system_accent1_600`
  on `system_accent1_0`, `system_accent3_600` on `system_neutral1_10`. The tone index is
  `Math.floorMod(chatId.hashCode(), 6)`, as `ShapeAvatar` picks it.
- **`SoundFocus`** (interface; `AndroidSoundFocus`): `request(): Boolean` asks for `AUDIOFOCUS_GAIN_TRANSIENT` (TRD
  §7.5, for playback and recording alike); `abandon()`; `val losses: SharedFlow<Unit>`, one for any loss and for
  `ACTION_AUDIO_BECOMING_NOISY`. The rules give focus up whenever playback or recording pauses or stops.
- **`EarpieceRouter`:** `start()` and `stop()`; while started and the output is the speaker (no device of type wired
  headset or headphones, `TYPE_USB_HEADSET`, Bluetooth A2DP or SCO, `TYPE_BLE_HEADSET`, `TYPE_BLE_SPEAKER` or
  `TYPE_HEARING_AID` in `AudioManager.getDevices(GET_DEVICES_OUTPUTS)`), it listens to `Sensor.TYPE_PROXIMITY` (the
  wake-up sensor when there is one). Near (distance below the sensor's maximum range): it takes a
  `PROXIMITY_SCREEN_OFF_WAKE_LOCK`, calls `AudioOut.setEarpiece(true)` (attributes `USAGE_VOICE_COMMUNICATION` and
  `setCommunicationDevice` with the built-in earpiece). Far: it releases the wake lock with
  `RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY` and calls `setEarpiece(false)` (`clearCommunicationDevice`, `USAGE_MEDIA`); the
  note keeps playing (spec question 3).
- **`PcmSource`** (interface; `MicPcmSource`): `open(): PcmStream?` (null without the permission or when the
  microphone cannot start); `PcmStream { fun read(block: FloatArray): Int; val silenced: StateFlow<Boolean>; fun
  close() }`. `MicPcmSource` uses `AudioRecord` with `MediaRecorder.AudioSource.MIC`, 48,000 Hz, `CHANNEL_IN_MONO`,
  `ENCODING_PCM_FLOAT` and a buffer of twice `getMinBufferSize`; `silenced` follows `AudioRecordingCallback`'s
  `isClientSilenced`.
- **`WavFile.kt`:** `WavWriter(file)` writes a 44-byte header (`RIFF`, size, `WAVE`, `fmt ` of size 16, format 3,
  one channel, 48,000 Hz, byte rate 192,000, block align 4, 32 bits, `data`, size) and appends float blocks;
  `fixSizes()` rewrites both sizes; `flush()`; `close()`. `WavReader.readLevels(file, blockSamples = 2400):
  FloatArray?` reads the samples to the end of the file in blocks, as `voice_file::read` does, and returns each
  block's RMS (null for a file that is not such a WAV).

### The voice rules (`core:data`, package `voice`)

What features use, as interfaces bound in `VoiceModule`; all `@Singleton`, on the main dispatcher.

- **`AppSound`:** one sound at a time. `val owner: StateFlow<SoundOwner?>` with `sealed interface SoundOwner`
  (`Voice(key: MediaKey)`, `Audio(key)`, `Video(key)`, `Recording`, `Preview`); `claim(owner)` sets it. The player
  and the recorder collect `owner` and stop when another claims; part 2 wires `InlinePlayers` into it.
- **`VoicePlayer`** (interface; `DefaultVoicePlayer` over `AudioOut`, `SoundFocus`, `EarpieceRouter`, `AppSound`,
  `VoiceRun`, `ConversationRepository`, `ChatRepository`, `MediaRepository`):
  - `val state: StateFlow<VoicePlayback?>`: `VoicePlayback(chat, messageId, kind, playing, positionMs, durationMs,
    speed, earpiece)`.
  - `play(item: Playable, fromMs: Long?)`, `pause()`, `seekTo(ms)`, `stop()`, `setSpeed(VoiceSpeed)`;
    `Playable(chat, messageId, sender, kind, path, durationMs, played, fromMe)`.
  - Play claims `AppSound`, asks `SoundFocus` (no focus, no playback), starts `EarpieceRouter` for a voice note only,
    and loads with `NowPlaying`: title the chat's name from `ChatRepository.chats`, else the contact's name from
    `ConversationRepository.contacts`, else "Voice message"; subtitle "Voice message" or "Audio" (the core keeps no
    audio file name, spec "Concerns"); initials from `initialsOf(title)`.
  - Starting an incoming voice note with `played` false calls `ConversationRepository.markPlayed(chat, messageId,
    sender)` once (AC-4); the sender comes from the `Playable`.
  - Speed: a voice note plays at the chat's `voiceSpeed` (`Normal` for a chat not in the list); `setSpeed` calls
    `setVoiceSpeed(chat, speed)` and applies at once. Audio files always play at 1×.
  - A loss from `SoundFocus.losses` pauses and does not resume (spec "Other apps' sound"); pausing stops the
    earpiece and gives focus up.
  - The message deleted while it plays (it leaves the run's window, below) stops it, and the run goes on from it.
  - The link ending (`bridge.state` reaching `Running(Unlinked)` or `Running(LoggedOut)`) stops playback.
- **`VoiceRun`** (B3): while a voice note plays, the run holds the chat open with `ConversationRepository.open(chat)`
  and lets go with `close(chat)` when the run ends; open is counted and sends no read mark, so the chat's window stays
  loaded after the owner leaves the chat and the chat is not marked read.
  - `next(chat, messageId): Playable?` reads that window and returns the next message after it if that is an incoming
    voice note with `played` false, passing own and played voice notes, or `null` at any other message (spec
    "Following on").
  - When a note starts, the run looks up the next one at once; one not downloaded is fetched with
    `MediaRepository.fetch(key, background = the chat is not on screen or ZapFast is in the background)`. Once its
    path is known it is loaded with `next = true`, so the player moves on without ending.
  - If the next note is not ready when the current one ends, the player holds at the current note's end
    (`pauseAtEndOfMediaItems` while a fetch is pending), so the player and the notification stay, and plays the next
    one as soon as its path is known. A `null` from `fetch` ends the run, and so does a refused return of the media
    service to the foreground (see "Risks").
- **`VoiceRecorder`** (interface; `DefaultVoiceRecorder` over `PcmSource`, `SoundFocus`, `AppSound`, `AppForeground`,
  `VoiceDrafts`):
  - `val state: StateFlow<RecorderState>`: `Idle`, `Recording(draft, elapsedMs, levels)`, `Paused(draft,
    elapsedMs, levels, reason: PauseReason?)`; `PauseReason { Cap, Interrupted, StorageFull }`.
  - `start(chat, quoteId): VoiceDraftId?` (null without the permission or a microphone), `pause()`, `resume()`,
    `stop(): StopResult` with `StopResult { Kept(draft, seconds, waveform), TooShort, Nothing }`, `discard()`.
  - It reads blocks of 2,400 samples (50 ms) from the stream on a `Dispatchers.IO` thread of its own, appends each
    to the draft's `recording.wav` through `WavWriter`, and adds its RMS (0 to 1) to `levels`. The header's sizes
    are fixed on pause and stop; the file is flushed every 20 blocks.
  - Time is counted in samples: `elapsedMs` is samples × 1000 / 48,000, so the fake `PcmSource` drives every timed
    rule. At 15 × 60 × 48,000 samples it pauses with `Cap` (AC-13).
  - A loss from `SoundFocus.losses`, `silenced` becoming true (another app took the microphone), or `AppForeground`
    going to the background pauses with `Interrupted` (AC-14). An `IOException` whose message holds `ENOSPC` pauses
    with `StorageFull`.
  - `stop()` under 48,000 samples deletes the draft and returns `TooShort`, for the tip (AC-10); otherwise it writes
    the seconds and `Waveform.fromLevels(levels)` with `VoiceDrafts.finish` and returns `Kept`. `Nothing` is the
    answer in `Idle`.
  - The link ending discards the recording.

### Unsent voice notes (`VoiceDrafts`)

- Each recording lives in `filesDir/voice/outgoing/<draft id>/`: `recording.wav` and `note.bin`. That folder is the
  app's own: `filesDir/zapfast` is the core's (CoreLauncher.kt 35), and item 13's `filesDir/uploads` is wiped at every
  start. TRD T-10, §5.1 and §7.5 are corrected to this path.
- `note.bin`, always rewritten whole to `note.tmp` and renamed over it, through `DataOutputStream`: a version byte
  (1); `writeUTF` the chat id; a boolean and, when true, `writeUTF` the quote id; `writeInt` the seconds (−1 while
  recording); `writeShort` the waveform's length (0 or 64) and its bytes; `writeLong` the creation time; a boolean
  and, when true, `writeUTF` the message id the core gave it (M4).
- **API:** `create(chat, quoteId): VoiceDraftId` (the folder and `note.bin`), `recording(id): File`,
  `finish(id, seconds, waveform)`, `stored(id, messageId)`, `delete(id)`, `wipe()`, `restore(): List<RestoredDraft>`
  with `RestoredDraft(id, chat, quoteId, seconds, waveform, createdAtMs)`.
- **At start** (`restore()`, called by `UploadQueue`'s `init` before its own `wipe()` of `filesDir/uploads`):
  - a folder whose `note.bin` holds a message id is deleted: the core already took that note, and a Retry would send
    it twice;
  - a folder with a readable `note.bin` and a recording becomes a `RestoredDraft`; when `note.bin` has no seconds,
    they and the waveform come from `WavReader.readLevels` (seconds from the sample count, the waveform with
    `Waveform.fromLevels`), and a recording shorter than one second is deleted instead;
  - any other folder or file in `outgoing` is deleted (AC-21).
- **Deleting:** a draft's folder goes when it is sent, discarded, or failed and deleted; all of `outgoing` when the
  link ends.

### Voice notes in the queue (`UploadQueue`, item 13's file)

- **The entry:** item 13's `Entry` gains `draft: VoiceDraftId?` and its `item: SendItem` becomes `SendItem?` (null for
  a voice note); a voice entry has `kind = Voice`, the recording's path, seconds and `VoiceFacts(waveform, played =
  false)`, which `PendingUpload` carries as `voice` and `draft`.
- **`fun sendVoice(chat: ChatId, draft: VoiceDraftId, quoteId: String?): UploadId`** adds one in `Waiting`, at the end
  of the list, as any other item (spec "One at a time, in order").
- **At start:** each `RestoredDraft` becomes an entry in `Failed(Interrupted)` ("Not sent" with Retry and Delete,
  AC-20), in creation order.
- **Its turn** skips preparation and calls `bridge.sendVoice(id, chat, path, quoteId)`. `Unreadable` ends it as
  `Failed(Unreadable)`; `NotRunning` as `Failed(Network)`. After `Sent` it reads `Sending` from item 13's `Stored`,
  and the queue calls `VoiceDrafts.stored(draft, messageId)`. Then item 13's rules: `Sent` removes it and deletes the
  draft; `Offline` puts it back as `WaitingForConnection`; every other failure ends it as `Failed` with the draft
  kept; the core stopping before `Stored` ends it as `Failed(Network)`, after `Stored` removes it and deletes the
  draft.
- **Retry** makes a new entry with the same draft, as item 13's Retry does, dropping the reply if the message replied
  to is gone. **Delete** removes it and deletes the draft.
- **Cancel:** a voice note still `Waiting` or `WaitingForConnection` leaves at once and its draft is deleted; once it
  has gone to the core it cannot be cancelled (fork requirement 5), and `cancel` does nothing for it.
- **The link ends:** item 13's rule, plus `VoiceDrafts.wipe()`.

### Keeping today's bubbles (B1)

Until part 2, voice notes and audio files draw as today's labelled bubble and stay out of the viewer:
- `BubbleContent.kt`: `picture` (126) and `tapsMedia` take only `Photo`, `Video` and `Gif`; the `Media` arm (261-264)
  draws `IconLine(contentIcon(content.kind.toContentKind()), mediaName(content.kind))` for `Voice` and `Audio`;
  `toContentKind` (314-319) maps them to `ContentKind.VoiceMessage` and `ContentKind.Audio`; `mediaName` (322-329)
  to the new strings `media_voice` ("Voice message") and `media_audio` ("Audio").
- `MediaSpoken.kt` (72-84): `Voice` and `Audio` read their length, as `Video` does.
- `ViewerViewModel.kt` (220): `itemOf` takes only `Photo`, `Video` and `Gif`.
- Tests: the existing bubble screenshot tests stay unchanged; `BubbleWordsTest` gains a voice note and an audio file.

### Logging

- No new log line in Kotlin holds audio, a path, a file name, a chat id, a chat name, a message id or a waveform;
  the draft id and the upload id may be logged.
- `toString` of `VoiceFacts`, `Playable`, `VoicePlayback`, `NowPlaying`, `RecorderState`, `RestoredDraft` and
  `StopResult` hides them (tested).
- The bridge's `Debug` arms hide them (tested), and the core's new code logs none of them (fork requirement 6).

### Order of work

1. **The fork change** (the owner, from their computer): "Fork requirements", with its tests, in item 13's fork
   pull request or after it; the fork's checks for both feature sets.
2. **`feature/voice-bridge`:** the submodule pointer; "Bridge contract" with its tests; the model types and
   `initialsOf`'s move; the Kotlin bridge, the mappers, the fakes and their tests; "Keeping today's bubbles". Checks:
   the core build, the Rust checks, `:core:model:test`, `:core:bridge:testDebugUnitTest`, then `./gradlew check`.
3. **`feature/voice-engine`,** in this order, each leaving the build green: `AutoDownload` and `fetch`; the engine in
   `core:media` (`WavFile`, `PcmSource`, `SoundFocus`, `AudioOut`, `EarpieceRouter`, `InitialsBitmap`,
   `VoicePlaybackService`, the manifests); `VoiceDrafts`; `AppSound`, `VoicePlayer`, `VoiceRun` and `VoiceRecorder`;
   the queue's voice entries; the device tests through `scripts/phone-tests.ps1`; the TRD lines, the system reviews
   and `CLAUDE.md`. Nothing on screen records or plays yet.
4. **Part 2** (after steps 3a and 3b merge): written into this plan, agreed, then built on `feature/voice-screens`.

### Risks

- **The fork change touches the send path of every voice note:** the desktop paths keep `caller: None` and their
  tests pass unchanged (fork requirement 7). Riskiest step: 1.
- **Memory on a 15-minute note:** the bridge holds the samples (about 170 MB as `f32`) while the core encodes them
  (spec "Risks and limits"); `voice_file::read` reads straight into one `Vec` sized from the file. Measured on both
  phones in AC-24; if either runs out of memory, the note is capped lower in a revision, with the owner's word.
- **The earpiece switch** rebuilds the audio track, a short gap at each switch; heard by hand on both phones (AC-7).
- **A run in the background that waits for a download:** the run fetches the next note while the current one plays,
  so it is usually ready. When it is not, the player holds paused at the end, and Android 12 and later may refuse the
  media service's return to the foreground when it plays on; the run then ends there, with its notification. Checked
  by hand on both phones with a slow download (AC-9); if the run ends this way on either phone, the owner hears it
  before part 2 is planned.
- **Battery savers on the OnePlus and the Moto** may stop the media service; checked by hand (AC-9). If they do, the
  note stops with its notification, since the service only follows the player.
- **A background run downloads notes** only through `fetch` with `background` true, which refuses roaming and Data
  Saver (`MediaRepositoryTest`, AC-6).
- **A kill while recording:** at most one flush (20 blocks, 1 s) of audio is lost, and the stale header is read to
  the end of the file (tested on both sides).

### Proof

Parts 1 and 2 together; the rows marked part 2 are written out when part 2 is planned.

| Criterion | Shown by |
|---|---|
| AC-1 | part 2: screenshot tests of the bubbles; `WaveformTest` (64 bars from levels and from samples, fewer than 64 levels, silence, none) and `VoiceFactsTest` now |
| AC-2 | `VoicePlayerTest` (play, pause, seek, end; a deleted note stops) on `FakeAudioOut`; part 2: UI tests; hands-on |
| AC-3 | `VoiceSpeedTest` (next); `voice_speed_maps_both_ways`; `ConversationMappersTest` (speed); `VoicePlayerTest` (chat's speed, audio at 1×); part 2: UI test; hands-on |
| AC-4 | `VoicePlayerTest.marksAnUnplayedNoteOnce` (with its sender); `voice_and_audio_content_maps` (played); `MediaMappersTest` (played); hands-on |
| AC-5 | `VoiceRunTest` (order, passes played and own, stops at a text and at an audio file, crosses senders, holds the chat open without a read mark, closes it at the end) |
| AC-6 | `AutoDownloadTest` (voice on metered, audio not); `MediaRepositoryTest` (`fetch` refuses roaming, Data Saver and no network in the background, returns the path, returns null on failure); hands-on |
| AC-7 | `EarpieceRouterTest` (near and far, each headset type) on Robolectric's sensor and audio shadows; hands-on on the OnePlus and the Moto |
| AC-8 | part 2: UI tests and the card's screenshot test |
| AC-9 | `VoicePlaybackServiceTest` (metadata, close button, public visibility, session activity's extras, stop on close, swipe and task removed, a refused promotion stops) on Robolectric; `VoiceRunTest` (next note queued ahead; holds at the end while a fetch is pending; ends on a refused return); `InitialsBitmapTest`; hands-on on both phones |
| AC-10 | `VoiceRecorderTest.tooShortIsNotSent` on `FakePcmSource`; part 2: UI tests; hands-on in "You" |
| AC-11 | part 2: UI tests; haptics by hand |
| AC-12 | `VoiceRecorderTest` (pause, resume adds, discard deletes); part 2: UI tests; hands-on |
| AC-13 | `VoiceRecorderTest.pausesAtFifteenMinutes` on `FakePcmSource` |
| AC-14 | `VoiceRecorderTest` (focus loss, silenced, background, storage full pause it); hands-on |
| AC-15 | part 2: UI test |
| AC-16 | part 2: UI tests with a permission fake; hands-on |
| AC-17 | `UploadQueueTest` (voice waits its turn, waits for the connection, sends, `Unreadable` and `NotRunning`, fails with each kind, retries, cancels while waiting only) on the fake core; `RealCoreBridgeTest` (`sendVoice`'s three results, the two commands); fork tests; part 2: screenshot tests |
| AC-18 | `UploadQueueTest.voiceCarriesTheReply`; part 2: view model test; hands-on in "You" |
| AC-19 | `VoicePlayerTest` (a loss pauses and does not resume, noisy pauses, focus given up on pause); `AppSoundTest`; hands-on |
| AC-20 | `VoiceDraftsTest` (`note.bin` round trip; restored as Not sent; a recording cut short restored with its length; a draft with a message id deleted); `WavFileTest` (header, stale size); `reads_a_recording_with_a_stale_size`; hands-on in "You" |
| AC-21 | `VoiceDraftsTest` (deleted after send, discard, delete, unlink; strays deleted at start) |
| AC-22 | part 2: screenshot tests (RTL, large text), UI tests, TalkBack by hand; `BubbleWordsTest` now |
| AC-23 | `toString` tests; `debug_hides_voice_fields`; logcat on the phone |
| AC-24 | hands-on: a 15-minute note in "You" on the OnePlus and the Moto, received and played on the primary phone |

Commands: the fork's checks for both feature sets; the Rust checks of `rust/zapfast-ffi`; `./gradlew
:core:model:test :core:bridge:testDebugUnitTest :core:media:testDebugUnitTest :core:data:testDebugUnitTest
:feature:conversation:testDebugUnitTest :feature:mediaviewer:testDebugUnitTest`, then `./gradlew check`; the device
tests through `scripts/phone-tests.ps1`. Hands-on runs happen only in "You" and the contact chat the owner named
(intent question 6), on the OnePlus and the Moto, and each test note is then deleted for everyone.

### Part 2: the screens

**Status:** Agreed (owner, 2026-12-26). Built on `feature/voice-screens`, on top of `feature/voice-engine`. Steps 3a and 3b of change 020
have merged, so part 2 includes the player card and playback in the background.

#### What it adds

- the voice note's bubble and the audio row;
- the mic: hold, slide, lock; the recording panel and its preview;
- voice notes that are not sent yet, in the upload's bubble;
- the player card, and opening a message from it or from the notification;
- one sound at a time, for the videos too.

#### Files

Paths are under `android/`. "Conversation" is `feature/conversation`'s main package, "design system" `core/designsystem`'s.

| File | Change |
|---|---|
| design system `component/VoiceNote.kt` | new: `VoiceNoteContent`, `AudioContent`, `VoiceButton`, "The bubble" |
| design system `component/RecordingPanel.kt` | new: `RecordingPanel`, `HoldStrip`, `HoldLock`, `LiveWaveform` |
| design system `component/WaveformSeekBar.kt` | `progress: () -> Float`, read while drawing; `enabled`; `onSeek` at the finger's lift, `onScrub` before it |
| design system `component/ActionButton.kt` | `micScale`; the mic's gesture area stays 56 dp, outside the scale |
| design system `component/Composer.kt` | `ComposerPill` gains `cover`: a slot drawn over the pill's surface, under the cards. It takes the touches; the field stays beneath it, keeps the keyboard and is hidden from TalkBack |
| design system `component/MessageBubble.kt` | `metaInContent = false`: when true the bubble lays out no meta line, and hands its meta colour down to the content |
| design system `expressive/PlayerControls.kt` | `ZapPlayPauseButton` gains size, playing radius, icon size, colours and `enabled`; the defaults are today's |
| design system `expressive/ButtonGroup.kt` | new `ZapActionPair`: two actions with connected corners |
| conversation `voice/VoiceController.kt`, `VoiceUi.kt`, `VoiceBubble.kt`, `HoldGesture.kt`, `RecordingArea.kt`, `MicPermission.kt` | new, "Types" |
| conversation `BubbleContent.kt`, `BubbleWords.kt`, `MediaSpoken.kt` | sounds draw `VoiceBubble`; the words for TalkBack |
| conversation `UploadBubble.kt` | "Voice notes on their way" |
| conversation `Composer.kt`, `ConversationScreen.kt`, `ConversationViewModel.kt` | the mic, the recording area, the dialog, the requests |
| conversation `MediaController.kt` | sounds never reach `onTap`; `AppSound` for the inline video |
| `feature/mediaviewer`: `ViewerViewModel.kt`, `ViewerScreen.kt`, `PlayerPage.kt` | `AppSound` for the full-screen video |
| `core/media/…/voice/PreviewOut.kt` (new), `AudioOut.kt`, `MediaModule.kt` | the preview's own player; `AudioOut.errors`, the message id, sent before it stops; the binding |
| `core/data/…/voice/VoicePreview.kt`, `VoiceNotes.kt`, `OpenRequests.kt` (new), `DataModule.kt` | "Types"; bindings |
| `core/data/…/voice/VoicePlayer.kt` | `setSpeed(chat, speed)`, kept for a chat until the chat list says the same; stops when another chat is opened, and when an unsent note leaves the queue; checks the file; `failures`; `VoicePlayback.title` |
| `core/data/…/voice/VoiceRecorder.kt` | `start` says why nothing records |
| `core/data/…/upload/UploadRepository.kt`, `UploadQueue.kt` | `keepVoice` |
| `app/src/main/AndroidManifest.xml`, `MainActivity.kt` | `launchMode="singleTop"`; reads `OpenChat`'s extras |
| `app/…/shell/MainShell.kt`, `PlayerCard.kt` (new) | the card and the requests, as parameters of `MainShell`, like `pictureInPictureClosed`; `MainShellViewModel()` keeps no parameters |
| `core/testing/…/FakeVoice.kt` (new), `FakeUploads.kt` | `FakeVoicePlayer`, `FakeVoiceRecorder`, `FakeVoicePreview`, `FakeVoiceNotes`; `keepVoice` |
| `core/samples/…/SampleConversations.kt`; `app/src/debug/…/SampleVoice.kt` (new), `SamplePages.kt` | the samples; a debug-only page with made-up voice notes for pictures and motion recordings |
| `strings.xml` of the design system, the conversation and the app | "Words" |
| tests | "Proof"; also `VoiceRecorderTest` (`StartResult`), `VoicePlayerTest` (`setSpeed`, the queue), `ViewerViewModelTest`, `ExoAudioOutTest` and `VoiceFakes.kt` (`errors`), those that build `ConversationViewModel`, `ConversationComposerTest.writableChatShowsFieldAndInertMic`, `MediaBubbleTest.aSoundIsItsNameAndLength` and the images with a voice note |
| `docs/design/DESIGN.md` §11; `docs/system-review/02`, `03`, `04`, `10`; `docs/system-review/checklists/04-…md`; `docs/testing.md`; `CLAUDE.md` | as built |

#### Types

```kotlin
// design system
sealed interface VoiceButton { Play; Pause; Download; Busy(fraction: Float?, cancel: Boolean); Retry; Unavailable }
fun VoiceNoteContent(levels: List<Float>, progress: () -> Float, button: VoiceButton, time: String, unplayed: Boolean,
    speed: VoiceSpeed?, enabled: Boolean, onButton: () -> Unit, onSeek: (Float) -> Unit, onSpeed: () -> Unit,
    meta: @Composable () -> Unit, modifier: Modifier)
fun AudioContent(name: String, progress: () -> Float, button: VoiceButton, time: String, size: String?, enabled: Boolean,
    onButton: () -> Unit, onSeek: (Float) -> Unit, meta: @Composable () -> Unit, modifier: Modifier)
fun HoldStrip(time: String, cancel: () -> Float, modifier: Modifier)
fun HoldLock(lock: () -> Float, modifier: Modifier)
fun RecordingPanel(time: String, bars: List<Float>, recording: Boolean, canResume: Boolean, preview: PreviewLook?,
    onDiscard, onPreview, onPause, onResume, onSend: () -> Unit, modifier: Modifier)   // PreviewLook(playing, progress: () -> Float)

// core:data
interface VoicePreview { val state: StateFlow<PreviewState?>; fun play(draft: VoiceDraftId); fun pause(); fun stop() }
data class PreviewState(val draft: VoiceDraftId, val playing: Boolean, val positionMs: Long, val durationMs: Long)
class OpenRequests { val asked: StateFlow<MessageRef?>; fun ask(ref: MessageRef); fun drop()
    fun take(chat: ChatId): MessageRef? }   // only a request for this chat; another's stays
interface VoiceNotes { fun send(chat: ChatId, quoteId: String?): Deferred<SendResult>; fun leave(chat: ChatId) }   // to their end, whoever asked
sealed interface SendResult { Sent(id: UploadId); TooShort; Nothing }
sealed interface StartResult { Started(draft: VoiceDraftId); NoMicrophone; StorageFull; Busy }   // VoiceRecorder.start
// member of UploadRepository: `Failed(Interrupted)`, in the same order as sendVoice, never sent by itself
fun keepVoice(chat: ChatId, note: StopResult.Kept, quoteId: String?)
// core:media, over a player of its own, released by stop()
interface PreviewOut { val state: StateFlow<OutState?>; fun play(path: String); fun pause(); fun stop() }

// conversation
sealed interface HoldEvent { Down; Moved(cancel: Float, lock: Float); Released; Cancelled; Locked }
sealed interface RecordingUi { None; Held(elapsedMs, recent); Panel(elapsedMs, bars, recording, canResume, preview) }
enum class PanelAction { Discard, Preview, Pause, Resume, Send }
data class Question(val goesOn: Boolean, val leaves: Boolean)
sealed interface VoiceEffect { Haptic(ZapHaptic); Say(@StringRes text, settings: Boolean); AskPermission; ToBottom(UploadId) }
class VoiceController(chat, scope, player, recorder, preview, notes, requests, media, chats, clock, reply: () -> String?, replySent: () -> Unit) {
    val ui: VoiceUi; val recording: StateFlow<RecordingUi>; val effects: Flow<VoiceEffect>
    fun onButton(message: ChatMessage); fun onSeek(message: ChatMessage, to: Float); fun onSpeed()
    fun onUpload(upload: PendingUpload, to: Float); fun onHold(event: HoldEvent, permission: Boolean); fun onPanel(action: PanelAction)
    val question: StateFlow<Question?>; fun onLeave(); fun onAnswer(discard: Boolean)
}
@Stable class VoiceUi(val playback: StateFlow<VoicePlayback?>, val fetching: StateFlow<String?>, val speed: StateFlow<VoiceSpeed>)
```

`RecordingArea` keeps the last `Moved` as state that the strip and the lock read while drawing. `toString` of each type with a chat, a message or bars says only its kind (F-SEC-8).

#### The bubble

- **Layout** (DESIGN §8 "Voice note"): the button, 44 dp, `primary`; beside it the 28 bars; under them the time, the unplayed dot (6 dp,
  `primary`) and at the end the meta line; the speed chip last. If time, dot and meta do not fit on one row (large text), the meta
  takes a row of its own. The bubble is 260 dp wide, or as wide as a bubble may be when that is less. A longer note is not wider.
- **The button:**

  | State | It shows | In the time's place | A tap |
  |---|---|---|---|
  | No file | the download arrow | the length | downloads, then plays |
  | Downloading | the wavy ring and a close icon | the length | cancels |
  | Failed | the retry icon | "Retry" | downloads again |
  | Gone from the primary phone | the retry icon | "No longer available" | asks that phone for it, as for a photo (spec 019) |
  | Downloaded | play or pause | the length, or the time played | plays or pauses |

  Play is a circle (radius 22), pause a rounded square (14); under reduced motion the change is at once.
- **The time** is the length before the note starts, and the time played while it plays or is paused; `lengthText`, with
  `TextStyle.tabular()`, so that nothing moves while it counts.
- **No waveform:** 28 even, low bars, as `WaveformSeekBar` draws an empty list today.
- **The chip** shows the chat's speed on each of its voice notes. A tap calls `VoicePlayer.setSpeed(chat, next)`, which always tells the
  core, and changes the sound at once if a voice note of that chat plays. The controller shows the asked speed at once and forgets it when the
  chat says the same, or after 10 s. A play right after the tap uses the asked speed.
- **Seeking:** a tap on the bars, or the lift of a finger that dragged along them, moves the playing point; while it drags only the
  bars follow. On a note that plays or is paused this is `seekTo(ms)`; on one that is not started, `play(item, fromMs)`; one without a
  file is fetched, and then plays from that point.
- **The audio row:** laid out as `DocumentRow`, with the button where the type icon is; "Audio", a straight 4 dp line to seek on, the
  time and the size. No bars, dot or chip.
- **Only the bubble that plays redraws:** `LocalVoice` holds one `VoiceUi` for the screen's life. A bubble asks "is it me" of the flow; only
  the one that is collects positions, reads them while drawing, and changes its text once a second.
- **Download, then play:** `MediaRepository.fetch(key, background = false)`, then `play`, unless another sound was started or the chat was left
  meanwhile. Without a connection: the existing notice.
- **A file gone from disk:** `play` looks for it first, off the main thread. When it is gone it calls `MediaRepository.fileMissing` and fetches
  it, as for a note without a file; no played receipt goes before there is sound. The same for the next note of a run. A damaged
  file stops, and its chat says so (`VoicePlayer.failures`); outside the chat nothing is said.
- **Message info** draws the same bubble with everything off (`enabled = false`).
- **Right to left:** the bubble mirrors; the bars and the audio line go on from left to right, as sound is drawn.
- **TalkBack** reads one item: "Voice message, 42 seconds, not played, 12:46" ("not played" only for an unplayed incoming one). Its click
  is "Play voice message" or "Pause"; actions: "Speed, 1.5 times", "Forward 5 seconds", "Back 5 seconds", and the existing ones.

#### The mic

- **The gesture** (`Modifier.holdToRecord`) is on the mic's own 56 dp, measured in the window, so that the growing mic moves no limit. One
  finger, from down to up. It reads its callbacks through `rememberUpdatedState` (change 005), and its area is excluded from
  Android's back gesture.

  | What happens | Event |
  |---|---|
  | The finger touches the mic | `Down` |
  | It moves | `Moved(cancel, lock)`: 0 to 1 towards each. `cancel` is 1 at 30 % of the window's width towards the start (right in a right-to-left layout), `lock` 1 at 80 dp up. Only the larger counts, the other is 0 |
  | `cancel` reaches 1 | `Cancelled` |
  | `lock` reaches 1 | `Locked` |
  | It lifts before either | `Released` |
  | The system takes the touch away | `Locked` |

- **What `VoiceController` does.** The recorder keeps the order, so what comes before `start` is done waits for it.

  | Event | Case | Then |
  |---|---|---|
  | `Down` | no permission | asks for it; this hold does nothing more |
  | `Down` | permission | `recorder.start`, which stops whatever plays; `CONFIRM` once it is `Started` |
  | `Down` | `NoMicrophone` (also any other write error), `StorageFull` | the snackbar; this hold does nothing more |
  | `Down` | `Busy`: another recording is still being put away | "Couldn't start recording"; this hold does nothing more |
  | `Released` | `Sent` | `VoiceNotes.send` stops and queues it with the reply; the reply mode ends; the list goes to the bottom (`reopenNewest` first when the newest are not loaded); `CONFIRM` |
  | `Released` | `TooShort` | the snackbar "Hold to record, release to send" |
  | `Cancelled` | | `discard`, `REJECT`; the reply stays |
  | `Locked` | | the panel, `SEGMENT_TICK` |

- **A note that was sent is sent,** also when the owner leaves the chat in the same moment: `VoiceNotes` runs in the app's own scope.
- **Nothing is sent by itself.** `Released` counts only while this hold's own recording is running. When the recorder pauses by itself during a hold
  (a call, another app, 15 minutes, a full phone), the hold is over: the panel shows, and lifting the finger does nothing.
- **While it is held,** `HoldStrip` covers the pill: the `error` dot, 10 dp, pulsing; the timer; "‹ Slide to cancel", moving with the finger
  and fading as it nears the cancel point. Above the mic `HoldLock`: a 48 × 72 dp pill with the lock and an arrow up, moving up with the
  finger. The mic grows to 1.3. The field stays under the strip, so the keyboard stays as it is and nothing moves under the finger.
- **TalkBack:** the mic's click starts a recording and locks it at once.
- **The permission:** `RECORD_AUDIO`, asked at the first hold. Refused: "Allow the microphone to record voice messages". Refused for good
  (a reason could be shown before asking and not after, or a second refusal): the same with "Settings", ZapFast's page there.

#### The recording panel

- It replaces the pill and the mic as soon as the hold is over; the keyboard closes. The reply card stays above it. From the top: the dot, the
  timer and the "Hands-free" chip; the bars, 4 dp; discard, the pair preview and pause, send; the hint (DESIGN VoiceRec).
- **Recording:** the newest bar at the end, preview off. **Paused:** the dot is still, the 64 bars of all of it, preview on, and the pause button
  is a mic that resumes. At 15 minutes resume is off. On a full phone the snackbar "Phone storage is full" shows once.
- **The preview** is `VoicePreview`, with a player of its own: no notification, receipt, earpiece or speed. It takes the phone's sound as the
  others do, and pauses when that is lost, when another sound starts and when ZapFast leaves the screen. At its end it goes back to
  the start. Resume, send and discard stop it first.
- **Send** does what `Released` does, the tip for a short one included.
- **The reply** is the one of the moment it is sent; the recording's note on disk keeps the one it began with, for a restart.
- **What happens to a recording:**

  | What | Result |
  |---|---|
  | Back, the top bar's arrow | the recorder pauses; "Discard voice message?" with "Discard" and "Keep recording" |
  | A request to open another chat (notification) | the same question first: `MainShell` sees the recording of the chat on top and does not open; that chat's `VoiceController` follows `OpenRequests.asked` and asks |
  | "Discard" | gone, `REJECT`; then what was asked for: the shell goes on, as the recorder is `Idle` |
  | "Keep recording", a tap outside, Back | the question goes; it records on if it was recording when the question came, else it stays paused (owner). A waiting request is dropped |
  | A call, another app, ZapFast out of sight | the recorder pauses; the panel shows |
  | The chat's screen is gone without a question (swiped from the recent apps) | `VoiceNotes.leave(chat)`, from `onCleared`: `stop`, then `keepVoice`: "Not sent" in its chat; under a second it is deleted |
  | The chat is not writable any more; unlinked | discarded |
  | The app's screen is made again (theme, language) | nothing: the panel reads the recorder's state |

- The panel shows only in the recording's own chat. While there is a recording, a long press selects nothing, TalkBack's select, react, forward and
  delete are left out, and opening the viewer, message info or forward pauses it.

#### Voice notes on their way

`UploadBubble` shows `VoiceNoteContent` with the recording's bars and length.

| Upload | The button | In the time's place | A tap on the button |
|---|---|---|---|
| Waiting, or no connection | a ring that does not turn, with a close icon | "Waiting" | cancels |
| Uploading | the ring, filling | the length | cancels |
| Sending | the full ring | the length | nothing |
| Failed | the retry icon | "Retry"; "Not sent" in the meta line | sends it again |

A tap or a drop on its bars plays the recording from that point, a second tap while it plays pauses it. It plays through `VoicePlayer` as an own,
played note with the id `u:` and the upload's. `DefaultVoicePlayer` follows `UploadRepository.uploads` and stops it when its upload is
`Sending` or gone, also outside the chat; nothing jumps to a `u:` id, and its file is never reported or fetched. TalkBack has "Play voice
message" as an action, as its click is Cancel or Retry. Delete, for a failed one, is in the selection bar (spec, "Revisions").

#### The player card

- `PlayerCard`, above the nav bar on the four tabs while `VoicePlayer.state` is not null: the chat's avatar, its name (`VoicePlayback.title`),
  "Voice message · 0:17 / 0:42" or "Audio · 0:17 / 0:42", pause or play (52 dp, `primary`, radius 26 and 18), close. When the nav bar
  slides away on scrolling, the card moves down by its height and stays. The lists get 80 dp more room at the bottom: the card's 72
  and a gap of 8. It comes and goes with the nav bar's fade. Only the card collects the positions.
- A tap asks `OpenRequests` for the message. **Another chat opened** stops the playback: when `VisibleChat.chat` becomes a chat other than the
  one that plays; null stops nothing. The viewer, message info, forward and the send preview over the same chat stop nothing.

#### Opening a message from outside

- The card and `MainActivity` only call `OpenRequests.ask`. `MainActivity` reads `OpenChat`'s extras in `onCreate`, only when nothing was saved
  and it was not started from the recent apps, and in `onNewIntent`; it takes them off the intent.
- `MainShell` waits until ZapFast is linked and the chat list is there, drops a request for a chat that is not in it, and calls `open(chat)`. While there is a recording in another chat it does not: it closes what lies over that
  chat, so that the question can be seen, and goes on once the recorder is `Idle`.
  `ConversationViewModel` takes a request for its own chat once its window is loaded, sets `openAt = OpenAt.Newest` if that is still
  null (or the list would go on to the unread divider), and calls `jumpTo`. A message
  that is gone gives the existing "message missing" words.
- With the camera or a picker on top, a tap on the notification only brings ZapFast to the front. Accepted.
- `MainActivity` is exported: another app could send these extras. They only open one of the owner's own chats.

#### One sound at a time

`MediaController` claims `SoundOwner.Video` when it starts the inline video, releases it at its end, and stops it when another claims.
`ViewerViewModel` does the same for the full-screen video, told by `PlayerPage` whether it sounds: a muted one claims nothing until its
sound is turned on. GIFs are silent and claim nothing.

#### Words

| Where | Words |
|---|---|
| `NoMicrophone`, also during a call | "Couldn't start recording" |
| `StorageFull` | "Phone storage is full" (existing) |
| The permission refused; its button | "Allow the microphone to record voice messages"; "Settings" |
| Too short | "Hold to record, release to send" |
| A damaged file | "Couldn't play the voice message", "Couldn't play the audio" |
| The strip | "Slide to cancel" |
| The panel | "Hands-free"; "Hold the mic to record · slide left to cancel · slide up to lock" |
| The question | "Discard voice message?", "Discard", "Keep recording" |
| TalkBack, the panel | "Discard recording", "Play recording", "Pause playback", "Pause recording", "Continue recording", "Send voice message" |
| TalkBack, the mic | "Record voice message" (existing) |
| TalkBack, the card | "Open chat", "Play", "Pause", "Close" |
| TalkBack, a sound's download | the words of a photo's (`MediaSpoken.kt`) |

#### Reduced motion

The dot does not pulse; the play button, the mic, the strip, the panel and the card change at once; the live bars still follow the voice.

#### Order of work

1. `core:data` and `core:media`: `VoicePreview`, `VoiceNotes`, `OpenRequests`, `errors` and `failures`, `StartResult`, `setSpeed(chat, speed)`, the file check, `keepVoice`; the fakes in
   `core:testing`.
2. The design system's parts with their screenshots.
3. The bubble and the audio row; uploads; one sound at a time.
4. The mic, the strip, the panel, the preview, the permission, the question.
5. The card, the requests, the manifest.
6. The sample page; pictures in dark and light for the owner (DESIGN §13); a motion recording; a release build.
7. Hands-on in "You" on both phones; the device tests; the documents; the review; the pull request.

Each step leaves the checks passing. Riskiest: step 4, one touch kept from the mic to the strip and the panel.

#### Risks

- **The touch is lost** when the composer changes under it: the mic stays the same composable in the same place until the hold is over. A UI
  test drags through the real screen to the lock and to cancel.
- **Redrawing:** a test counts recompositions of the other bubbles while one plays: none. Judged by eye on a release build.
- **`singleTop`** changes how links open ZapFast later: plans 030 and 031 count on the same change.
- **A test recording that reaches real people:** hands-on runs record and send only in "You", and delete what they sent (P2-2, P2-3).

#### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `VoiceNoteScreenshotTest`: incoming, own, unplayed, playing, paused, no waveform, each state of the button, audio; dark, light, RTL, large text |
| AC-2 | `VoiceBubbleTest`: `playsAndPauses`, `aTapAndADropSeek`, `aDropOnANewNotePlaysFromThere`, `onlyThePlayingOneRedraws`; hands-on |
| AC-3 | `VoiceControllerTest.theSpeedShowsAtOnce`, `VoicePlayerTest.theSpeedIsKeptWithNothingPlaying`; hands-on across a restart |
| AC-4, AC-5 | part 1; `VoicePlayerTest`: `aMissingFileIsFetchedBeforeItIsMarked`, `aDamagedFileIsSaid`; hands-on |
| AC-6 | part 1; `VoiceControllerTest`: `aTapFetchesThenPlays`, `anotherTapMeanwhileWins`, `offlineSaysSo`; hands-on |
| AC-7 | hands-on on the OnePlus and on the Moto |
| AC-8 | `PlayerCardTest`: `hiddenOverAChat`, `pauseCloseOpen`, `audioSaysAudio`; `VoicePlayerTest.anotherChatStopsIt`; screenshots |
| AC-9 | `OpenRequestsTest.anotherChatsRequestStays`; `MainShellTest`: `aRequestWaitsForTheChats`, `anUnknownChatIsIgnored`; `OpenIntentTest` of `openRequestOf(intent, restored)`; hands-on on both phones |
| AC-10, AC-11 | `HoldToRecordTest` on the real screen: `releaseSends`, `underASecondShowsTheTip`, `slidingDiscards`, `upLocks`, `rightToLeftCancelsToTheRight`, `aLostTouchLocks`; `VoiceNotesTest.aNoteSentWhileLeavingStillGoes`; hands-on in "You" |
| AC-12 | `RecordingAreaTest`: `pausePreviewResumeSend`, `discardKeepsTheReply`; `VoicePreviewTest`; hands-on |
| AC-13, AC-14 | part 1; `VoiceControllerTest.aReleaseAfterAnInterruptionSendsNothing`, also at 15 minutes; `RecordingAreaTest`: `theCapTurnsResumeOff`, `aFullPhoneSaysSo`; hands-on |
| AC-15 | `RecordingAreaTest`: `backAsks`, `keepingGoesOnRecording`, `keepingAPausedOneStaysPaused`, `aRequestWaitsForTheAnswer`, `keepingDropsTheRequest`; `VoiceControllerTest.anotherChatsRecordingIsNeverSentHere` |
| AC-16 | `MicPermissionTest`: `asksOnce`, `refused`, `refusedForGood`; hands-on on the debug app |
| AC-17 | `UploadBubbleTest` and screenshots of each state; `VoicePlayerTest.anUploadStopsWhenItIsSent`; hands-on |
| AC-18 | `VoiceControllerTest.theReplyGoesWithIt`; hands-on in "You" |
| AC-19 | `MediaControllerTest`, `ViewerViewModelTest`: another claims, muted claims nothing; hands-on with music, and a call the owner makes |
| AC-20, AC-21 | part 1; `VoiceNotesTest.leavingKeepsIt`; hands-on: stopped with one waiting, and with one being recorded |
| AC-22 | RTL and large-text screenshots; `VoiceBubbleTest.theWordsAndActions`, `RecordingAreaTest.aClickLocksWithTalkBack`, `reducedMotionKeepsTheDotStill`; TalkBack by hand |
| AC-23 | `toString` tests of the new types; logcat of the hands-on run |
| AC-24 | 15 minutes in "You", on the OnePlus and on the Moto |

#### Questions for the owner on part 2

- **P2-1. The look while the mic is held, and the audio row,** have no design. May they be built from the spec and DESIGN's parts, and shown
  as pictures before the merge? **Answer:** yes, show pictures (owner, 2026-12-26).
- **P2-2. Test recordings pick up the sound of the room.** May Claude record notes of a few seconds in "You" while the owner is away, and
  delete them after? **Answer:** yes, in "You" only, on both phones (owner, 2026-12-26).
- **P2-3. The 15-minute note** (AC-24) records the room for 15 minutes. Who starts it? **Answer:** Claude may do it, in "You", on each phone,
  and delete it (owner, 2026-12-26).
- **P2-4. "Keep recording":** go on, or stay paused? **Answer:** go on recording (owner, 2026-12-26).
- **P2-5. Listening to a voice note that is still being sent:** may the playback stop the moment it is sent? **Answer:** yes (owner,
  2026-12-26).

### Rejected alternatives

- **Passing the samples across the bridge** (`FfiCommand::SendVoice` with a list of floats): 15 minutes is 43 million
  numbers through UniFFI; TRD T-10 chose the file.
- **Encoding Opus in the app:** the core already encodes and works out the waveform; a second encoder is more code
  and another library (spec "Alternatives considered").
- **Matching the app's voice note to the new own message by chat and time:** the primary phone can send one at the
  same moment; only the caller is exact.
- **A separate queue for voice notes:** the spec keeps one order for every upload; item 13's queue already has it.
- **A new `:core:voice` module:** TRD §3 and §6.2 give the player and the recorder to `core:media`, and features
  reach app state only through `core:data`.
- **Starting the media service only when ZapFast goes to the background:** Android 12 and later forbid that start.
- **Media3's own audio focus:** it would resume after a short loss, which the spec forbids.
- **Keeping unsent voice notes in the core:** the core keeps text drafts only, and the recording is the app's file.
- **`kotlinx-serialization` for `note.bin`:** the app has no serialization library; eight fields in a
  `DataOutputStream` need none.
- **Telephony state to pause recording on a call:** needs `READ_PHONE_STATE`; the call takes audio focus anyway.

## Questions for the owner

1. **The TRD lines:** may this change's pull request correct the three TRD lines (§7.1 the media service and its
   permission, §8.6 28 bars, §7.5 even bars for notes sent without a waveform)? Recommendation: yes, in the
   engine pull request. **Answer:** yes (owner, 2026-12-22).
2. **The fork change:** add the voice commit to item 13's fork pull request if it is still open, otherwise a second
   fork pull request? Recommendation: yes. **Answer:** yes (owner, 2026-12-22).
3. **The notification's picture before avatars exist:** the chat's initials on a coloured circle until the core
   gives the app avatars. Recommendation: yes. **Answer:** yes (owner, 2026-12-22).
4. **EGM review of this plan:** run it in this cloud session, as for the spec? Recommendation: run it before the plan
   is agreed. **Answer:** yes (owner, 2026-12-22); run 2026-12-22, its fixes applied (owner, 2026-12-22: "Apply the
   review fixes to the plan.").

## Decided while building

- 2026-12-26, the fork (its requirements 1, 4 and 5): a voice note with a caller takes a turn in the chat's line and is watched as item
  13's uploads are, instead of a `caller` on `Command::Outbound`. So one that is ready after a sign-out ends as `Cancelled` (by the
  plan's way it could have gone out from the account linked next), a connection that stands still for two minutes ends it as
  `Network` (a voice upload would have waited without a limit, and the queue with it), and `cancelUpload` works for it. It reports
  progress as a file does, which the app may leave out. The window's own recordings are sent as before.
  - From its review (5 small, all fixed): a cancel counts until the note's turn, and while it is encoded; the task that sends it has
    tests of its own.
  - So "Voice notes in the queue" and AC-17's proof change: a voice note given to the core can be cancelled, as a file can.
- 2026-12-26, the bridge: `UploadKind.Voice` and the queue's fields wait for `feature/voice-engine`, with the queue that uses them. Until
  the screens, a voice note's bubble says its length too ("Voice message (0:42)"), as the core's label did. `AutoDownload` came with the
  bridge, not with the engine; the bubble's tests went into `MediaBubbleTest`.
  - From its review (1 important, 5 small, all fixed): message info counts a voice note as played in its new form; the reply card keeps
    the length; `sendVoice` says so when the core stopped while the recording was read; a waveform that is not 64 bars from 0 to
    100 is left out; the samples have the new form.
- 2026-12-26, the engine:
  - `UploadRepository.sendVoice` takes the recorder's `StopResult.Kept` (draft, seconds, bars) instead of the draft alone, so the bubble
    has its length and bars at once. The queue makes a `SendItem` of the recording, so `Entry.item` stays as it was.
  - `RecorderState.Recording` carries the last 64 levels (`recent`), not all of them: fifteen minutes are 18,000. `Paused` carries the 64
    bars of all of it, for the preview.
  - `PcmStream.read` suspends, so that stopping cancels it. `AudioOut` gains `clearNext` and `holdAtEnd`; its state is null when nothing
    is loaded, and names the message that plays, since the player goes on to the next by itself.
  - The run follows `MediaRepository.gone` for a deleted message, not the window, which may drop old messages too. What comes next is
    looked up again whenever the chat changes.
  - The service's buttons and its tap are in `VoiceSession`, tested without the service. `TYPE_USB_DEVICE` counts as headphones too.
  - `UploadFailure.Interrupted` is new. `note.bin` is put in place by an atomic move (`renameTo` does not replace on Windows, where
    the tests run).
  - From its review (9 important, 5 small, all fixed): while the core has a voice note, `note.bin` is called `note.stored` instead of holding
    the message id: that needs no room on a full phone, and is taken back when the message fails after all. `SoundFocus` knows its
    holder, so that the player and the recorder cannot give away each other's. The recorder's steps run to their end without
    whoever asked. The session tells other apps neither the chat nor the message (they are in the item's tag), and offers no
    previous or next. A player stopped from outside counts as closed.
  - From the second look at those fixes (2 important, 4 small, all fixed): a recording whose asker is gone is dropped; the recorder's steps
    go in the order they were asked for; a service that is on its way out leaves the next note alone. `PlaybackTest` plays silent
    recordings through the real player on a device.
- 2026-12-26, from the review of part 2: a recording cut short gets its sizes put right when it is restored; players would have played nothing.
- 2026-12-26 (owner): tests rotate between the OnePlus and the Moto, so the checks the spec asks of both phones are done on both.
- 2026-12-26, the screens (part 2):
  - `VoiceController` became `SoundsController` (playing) and `RecordingController` (recording), behind `ChatVoice`; what they need is
    injected as `VoiceParts`. `VoiceNotes.leave` takes the reply too, for the note that is kept.
  - The pair in the panel is drawn in `RecordingPanel.kt`; there is no `ZapActionPair`. `PreviewOut` has its own small state.
  - A sound's bubble offers its actions to TalkBack; while there is a recording, select, react and delete are still read out and do nothing,
    and forward pauses it.
  - The hold is measured from where the finger went down, in the window. `VoiceUi` carries a hook with which a test counts compositions.
  - A damaged file says "Couldn't play this message", for a voice note and an audio file alike.
  - The shell's part is `ShellVoice` with its view model: it holds a request back while another chat has a recording.
  - The full-screen video claims its sound while it is heard, and gives it back when it is paused or muted (`VideoSound`).
  - `VoicePlaybackService` is not exported (the plan said it is): only ZapFast connects to it, and headset buttons reach the session
    through Android. `MODIFY_AUDIO_SETTINGS` is declared for the earpiece.
