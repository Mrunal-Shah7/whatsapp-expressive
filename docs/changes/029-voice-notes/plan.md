# Plan: voice notes

**Status:** Draft
**Triage:** [TR-056](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/voice-bridge`, then
`feature/voice-engine`, from `main`; part 2 on `feature/voice-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

As for item 13 (plan 028, pull request 58, "Two parts"), this plan holds now only what overhaul step 3a
([TR-052](../../triage.md), change 025, the conversation and composer) and step 3b (the chat list and the shell,
with the nav bar) do not touch; the screens are added once those steps merge (CLAUDE.md, the cycle, rule 10).

- **Part 1, this plan:** the voice addendum to item 13's fork change, the bridge, the model types, the download
  rules, the new `:core:voice` module (the recorder, the player, the earpiece, the media session service and the
  notification), the store of unsent voice notes, voice notes in item 13's upload queue, and the logging rules.
- **Part 2, added to this plan after steps 3a and 3b merge:** the bubbles, the mic and the recording panel, the
  upload bubbles of voice notes, the player card, the wiring of the inline video into "one sound at a time", and
  their screenshots. The section "Part 2" below lists what it will hold; the plan goes back to the owner for
  agreement then.
- **When building starts:** nothing is built in this environment. Building starts in the owner's own Claude Code
  session once the UI overhaul (steps 2b, 3a and 3b) is done and item 13's part 1 has merged (owner, 2026-12-22,
  on item 13's plan question 4: "Nothing to be built in this environment. It waits until the UI overhaul is
  done."). Part 1 builds on item 13's `UploadRepository` and its outcome events, so it follows item 13's part 1.

### Fork requirements

The spec's check comes out as expected: the app cannot tell which voice note failed today. A failed upload reaches
it only as `Command::Sent { id: "" }` turned into a general `Event::Error`, a refusal as `SendRefused` with
`Unsent::Voice` (unheard by the bridge, `map.rs` 450), and the read-only check as a bare `Event::Error`; and with the
primary phone sending too, a new own voice message cannot be matched to the app's send. So the fork change is
needed (spec question 6). It joins item 13's fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`
(plan 028, pull request 58, "Fork requirements"), made by the owner from their
computer, as one more commit with its own tests. If item 13's fork pull request has already merged, it is a second
fork pull request in the same form (owner, 2026-12-22, plan question 2). Desktop voice sends keep their meaning: `SendRefused` with `Unsent::Voice`,
`Event::Error` and every existing core test stay as they are.

1. **The caller on the command:** `Command::SendVoice { chat, samples, quoting }` (backend.rs, beside `SendUpload`)
   gains `caller: Option<String>`. Every existing construction passes `None`: `app.rs` 11412 and 11441, `demo.rs`,
   `demo/tour/session.rs` 266, `worker/blocking.rs` 185 and the tests.
2. **Refusals for a caller** report item 13's `Event::UploadOutcome { caller, chat, result: Failed(Refused(_)) }`
   instead of `SendRefused` or `Event::Error`:
   - the blocked check (`refuse_blocked`, worker/blocking.rs 185), as `Refusal::Blocked`;
   - the read-only check in `handle_command` (worker.rs 7570-7627), as `Refusal::ReadOnly`;
   - in `send_voice` (worker.rs 12314): the quote failure, as `Refusal::QuoteUnavailable`, and no connected client,
     as `Refusal::Offline`.
3. **The task's errors for a caller:** the spawned task in `send_voice` reports through item 13's internal
   `Command::UploadFailed { caller, chat, result }`:
   - no samples, or all of them not finite, is `Failed(Unreadable)`, checked before encoding;
   - an error from the upload call inside `prepare_voice` (worker.rs 14165) is `Failed(Network)`;
   - any other error (encoding, the waveform, the message) is `Failed(Other)`.
   Without a caller, today's `Command::Sent { id: "" }` with today's text stays.
4. **Stored and sent:** `Command::Outbound { chat, row, raw, turn }` (worker.rs 8048) gains
   `caller: Option<String>`; the voice task passes its caller, every other construction `None`. `outbound` uses
   `caller.or(turn's caller)` and so, for a voice note, reports `Stored { id }` before `store_message(row)`, records
   `upload_callers`, and handles the server's answer in `Command::Sent` as item 13's requirement 7 says (`Sent { id }`,
   or the row deleted and `Failed(Rejected)`).
5. **No progress and no cancel:** a voice upload sends no `UploadProgress` and has no gate; once sent to the core it
   ends in `Sent` or `Failed`.
6. **Nothing private crosses or is logged:** no outcome carries text; the new code adds no `log::` line with samples,
   a JID or a quote.
7. **Core tests** (worker.rs, beside item 13's upload tests), each asserting exactly one final outcome:
   - `a_voice_send_with_a_caller_reports_stored_then_sent`: `Stored` comes before the `Messages` event of its row,
     the row is a voice note with `voice_note: true`, a waveform of 64 and its seconds; `Sent` carries the same id;
   - `a_voice_send_refused_for_each_reason_reports_one_failure`: blocked, read-only, offline, quote gone; no
     `SendRefused`, no `Event::Error`;
   - `a_voice_upload_error_reports_network`, `a_voice_send_with_no_samples_reports_unreadable`;
   - `a_refused_voice_message_is_deleted_and_reported_rejected`;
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
    status is `Delivery::Played`; incoming and own alike);
  - `FfiReceipt` (612) is unchanged: `Played` still reads as `Read` everywhere else.
- **`api.rs`, chat:** `FfiChat` (543) gains `voice_speed: FfiVoiceSpeed`, `enum FfiVoiceSpeed { Normal,
  OneAndHalf, Double }` (an enum, since `FfiChat` derives `Eq`).
- **`api.rs`, commands:** `FfiCommand::MarkPlayed { chat: String, message: String, sender: String }` and
  `FfiCommand::SetChatVoiceSpeed { chat: String, speed: FfiVoiceSpeed }`. Their `Debug` arms print the variant and
  the speed only.
- **`messages.rs`:** `Content::Audio { media, seconds, voice_note, waveform }` maps through `media()` (about 150) to
  `FfiContent::Media` with kind `Voice` when `voice_note`, else `Audio`; `seconds`, `waveform` (as sent, 64 bytes or
  empty), the media's size, MIME type, path and file name (none for a voice note); `played` from the status, which
  `media()` now takes. It no longer maps to `FfiContent::Labelled` (129).
- **`chats.rs`:** `voice_speed` from `Chat.voice_speed`: within 0.01 of 1.5 is `OneAndHalf`, of 2.0 is `Double`,
  anything else or none is `Normal`.
- **`map.rs`:** `command()` maps `MarkPlayed` to `Command::MarkPlayed { chat, message, sender, receipts: true }` (the
  core then follows the account's setting, as for read receipts, spec 016) and `SetChatVoiceSpeed` to `speed: None`
  for `Normal`, `Some(1.5)` and `Some(2.0)`. `exposed()` (89-105) lists `SendVoice`, `MarkPlayed` and
  `SetChatVoiceSpeed` as exposed, moved from the unexposed list (161, 174, 187). `SendRefused` with `Unsent::Voice`
  stays unheard.
- **Tests (`tests.rs`):** `voice_commands_are_exposed_and_map`, `voice_and_audio_content_maps`,
  `voice_speed_maps_both_ways`, `debug_hides_voice_fields`; in `voice_file.rs`: `reads_a_recording`,
  `reads_a_recording_with_a_stale_size`, `refuses_other_formats`, `refuses_a_recording_too_long`.

### Files that change

Part 1 only. Paths under `android/` are abbreviated as in the system reviews: `model/` is
`core/model/src/main/kotlin/com/xenostar/zapfast/core/model/`; `data/`, `bridge/` and `voice/` likewise.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of "Fork requirements" (with item 13's, if together) |
| `rust/zapfast-ffi/src/voice_file.rs` | new: "Bridge contract" |
| `rust/zapfast-ffi/src/api.rs`, `core.rs`, `map.rs`, `messages.rs`, `chats.rs`, `lib.rs`, `tests.rs` | edited: "Bridge contract"; `lib.rs` declares `voice_file` |
| `android/core/model/…/model/Media.kt` | edited: `MediaKind` gains `Voice` and `Audio`; `VoiceFacts(waveform: ByteArray, played: Boolean)` with `equals` and `hashCode` over the bytes and a `toString` that prints only `played` |
| `android/core/model/…/model/Message.kt` | edited: `MessageContent.Media` gains `voice: VoiceFacts? = null` (set for `Voice`) |
| `android/core/model/…/model/ChatSummary.kt` | edited: `ChatSummary` gains `voiceSpeed: VoiceSpeed = VoiceSpeed.Normal`; `enum class VoiceSpeed(val factor: Float) { Normal(1f), OneAndHalf(1.5f), Double(2f); fun next() }` |
| `android/core/model/…/model/Upload.kt` | edited (item 13's file): `PendingUpload` gains `voice: VoiceFacts?`; `UploadFailure` gains `Interrupted` ("Not sent" after a stop) |
| `android/core/model/…/model/Voice.kt` | new: `object OpenChat { EXTRA_CHAT, EXTRA_MESSAGE }`; `VoiceSend(chat, recording: VoiceDraftId, quoteId)`, `VoiceDraftId` (value class over a UUID string), `Waveform.fromLevels(levels: FloatArray): ByteArray` (64 bars: the root mean square of the 50 ms levels in each 64th of the recording, divided by the loudest and scaled to 0 to 100, as the core's `voice::waveform` does from samples) and `Waveform.bars(waveform: ByteArray, count = 28): FloatArray` (each of 28 bars the largest of its share of the 64, with 0 to 100 read as 0 to 1; an empty waveform gives 28 bars at 0.15) |
| `android/core/bridge/…/bridge/MediaMappers.kt`, `ConversationMappers.kt`, `RealCoreBridge.kt` | edited: the new kinds and `voice`; `FfiChat.voiceSpeed`; `markPlayed(chat, id, sender)`, `setVoiceSpeed(chat, speed)` send the commands; `sendVoice(id: UploadId, chat, path, quoteId): Result<Unit>` calls `CoreHandle.sendVoiceFile` on `@UploadDispatcher`, and an `FfiException` is a failure with no text kept |
| `android/core/bridge/…/bridge/CoreBridge.kt`, `CoreLauncher.kt` | edited: the three functions above; `CoreHandle.sendVoiceFile(caller, chat, path, quoteId)` forwarded by `ZapCoreHandle` |
| `android/core/testing/…/FakeCoreBridge.kt` | edited: records `markPlayed`, `setVoiceSpeed` and `sendVoice` calls; `voiceResult` decides what `sendVoice` returns |
| `android/core/data/…/data/media/AutoDownload.kt` | edited: on `Metered`, `Voice` is allowed too; `Audio` follows `Unmetered` only (spec "Automatic downloads") |
| `android/core/data/…/data/media/MediaRepository.kt` | edited: `download(key, asked: Boolean = true)`; `fun backgroundDownload(key)`, a tap's download that is refused on `Roaming` and `Restricted` (Data Saver) and then returns `false` (spec "Following on") |
| `android/core/data/…/data/upload/UploadRepository.kt` | edited (item 13's file): "Voice notes in the queue" |
| `android/core/data/…/data/voice/VoiceDrafts.kt` | new: "Unsent voice notes" |
| `android/core/data/…/data/ConversationRepository.kt` | edited: `markPlayed(chat, message)` (the sender from the message) and `setVoiceSpeed(chat, speed)` |
| `android/core/data/…/data/DataModule.kt` | edited: binds `VoiceDrafts` |
| `android/core/voice/` | new module, "The voice module" |
| `android/settings.gradle.kts` | edited: `include(":core:voice")` |
| `android/gradle/libs.versions.toml` | edited: `androidx-media3-session` (version `media3`, 1.11.1) |
| `android/app/build.gradle.kts` | edited: `implementation(project(":core:voice"))` |
| `android/core/voice/src/main/AndroidManifest.xml` | new: `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`; the service `VoicePlaybackService` with `android:foregroundServiceType="mediaPlayback"`, `exported="true"` and the intent filter `androidx.media3.session.MediaSessionService` |
| tests | new and edited: see "Proof" |
| `TRD.md` | §7.1's manifest adds `FOREGROUND_SERVICE_MEDIA_PLAYBACK` and the service; §8.6 reads 28 bars; §7.5's waveform of notes sent without one reads "even bars" (spec "Concerns"; the owner agreed, plan question 1) |
| `CLAUDE.md` | edited: the test counts in "Commands"; `:core:voice` in the module list |
| `docs/system-review/04-media-voice-and-expressions.md`, `03-conversation-and-messaging.md`, `10-platform.md` | edited: how voice notes work, the new module's files, the fork change; the planned-changes rows |

Migrations: none. Unsent voice notes are new files; nothing old is read.

### The voice module (`android/core/voice`)

A library module on the `zapfast.android.library` convention, namespace `com.xenostar.zapfast.core.voice`,
depending on `:core:model`, `:core:data`, `media3-exoplayer`, `media3-session` and Hilt. Every class is
`@Singleton` and runs on the main thread unless it says otherwise.

- **`AppSound`:** one sound at a time. `val owner: StateFlow<SoundOwner?>` with `sealed interface SoundOwner`
  (`Voice(key: MediaKey)`, `Audio(key)`, `Video(key)`, `Recording`, `Preview`). `claim(owner)` sets it; each player
  collects `owner` and stops itself when another owner claims. Part 2 wires `InlinePlayers` into it.
- **`SoundFocus`:** asks `AudioManager` for focus with `AUDIOFOCUS_GAIN_TRANSIENT` while a voice note, an audio file
  or the preview plays, and `AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE` while recording; abandons it when they stop. A
  loss of any kind pauses and does not resume (spec "Other apps' sound"). `ACTION_AUDIO_BECOMING_NOISY` pauses too.
- **`VoicePlayer`:** one `ExoPlayer` for the app, built with `handleAudioFocus = false` (`SoundFocus` decides) and
  `USAGE_MEDIA`, `CONTENT_TYPE_SPEECH`.
  - `val state: StateFlow<VoicePlayback?>`: `VoicePlayback(chat, messageId, kind, playing, positionMs, durationMs,
    speed, earpiece)`; position read every 50 ms while playing.
  - `play(item: Playable, fromMs: Long?)`, `pause()`, `seekTo(ms)`, `stop()`, `setSpeed(VoiceSpeed)`
    (`PlaybackParameters(factor)`, pitch kept); `Playable(chat, messageId, sender, kind, path, durationMs, played)`.
  - Starting an unplayed incoming voice note calls `ConversationRepository.markPlayed` once (AC-4).
  - **The run:** on `STATE_ENDED` of a voice note it asks `VoiceRun.next(chat, messageId)`, which reads the chat's
    messages from `ConversationRepository.conversation(chat)` and returns the next message after it if that is an
    incoming unplayed voice note, passing own and played voice notes, or `null` at any other message (spec
    "Following on"). A next note not downloaded is downloaded first: in the visible chat with `download(key)`,
    otherwise with `backgroundDownload(key)`, and a `false` or a failure ends the run. A note deleted while playing
    stops and the run goes on from it.
  - The playing chat's `voiceSpeed` is read from `ChatRepository`; a change applies at once.
- **`EarpieceRouter`:** while a voice note plays through the speaker (no wired headset, no Bluetooth A2DP or SCO
  output in `AudioManager.getDevices(GET_DEVICES_OUTPUTS)`), it listens to `Sensor.TYPE_PROXIMITY` (wake-up sensor
  when there is one). Near (distance below the sensor's maximum range): it takes a
  `PROXIMITY_SCREEN_OFF_WAKE_LOCK`, sets the player's audio attributes to `USAGE_VOICE_COMMUNICATION` and calls
  `setCommunicationDevice` with the built-in earpiece. Far: it releases the wake lock with
  `RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY`, calls `clearCommunicationDevice` and goes back to `USAGE_MEDIA`; the note
  keeps playing (spec question 3). Audio files and the preview never use it. It stops listening when playback
  stops or pauses.
- **`VoiceRecorder`:**
  - `val state: StateFlow<RecorderState>`: `Idle`, `Recording(draft, elapsedMs, levels)`, `Paused(draft,
    elapsedMs, levels, reason: PauseReason?)`; `PauseReason { Cap, Interrupted, StorageFull }`.
  - `start(chat, quoteId): VoiceDraftId?` (null without the permission), `pause()`, `resume()`, `stop()` (ends the
    recording; the file stays for `send` or `discard`), `discard()`.
  - `AudioRecord` with `MediaRecorder.AudioSource.MIC`, 48,000 Hz, `CHANNEL_IN_MONO`, `ENCODING_PCM_FLOAT`, a buffer
    of twice `getMinBufferSize`, read on a `Dispatchers.IO` thread of its own in blocks of 2,400 samples (50 ms).
  - Each block is appended to `recording.wav` (see "Unsent voice notes") and its RMS becomes one level (0 to 1) for
    the live waveform. The header's sizes are rewritten on pause and stop; the file is flushed every 20 blocks.
  - At 15 × 60 × 48,000 samples it pauses with `Cap` (AC-13). A focus loss, `AudioRecordingCallback` reporting the
    client silenced (another app took the microphone), or `AppForeground` going to the background pauses with
    `Interrupted` (AC-14). A write error with `ENOSPC` pauses with `StorageFull`.
  - Under one second, `stop()` discards and reports `TooShort`, for the tip (AC-10).
  - The clock is injected (`TimeSource`), so the cap and the short check are tested with a fake clock.
- **`VoicePlaybackService`:** a `MediaSessionService` holding one `MediaSession` over `VoicePlayer`'s player.
  `VoicePlayer` starts it with `startForegroundService` when a note starts playing while ZapFast is in the
  background or the chat is not visible, and Media3's notification provider shows the media notification.
  - The session's `MediaMetadata`: title the chat's name, artist "Voice message" or the audio file's name, artwork
    the chat's avatar when the core has one, otherwise an initials bitmap (`InitialsBitmap.draw(name)`, 256 px: the
    name's first letters on the colour `ShapeAvatar` picks for that chat, drawn on a `Canvas`; owner, 2026-12-22, plan question 3). The notification's visibility is public, so the lock screen shows it (spec
    question 11).
  - Its session activity is an immutable `PendingIntent` for the app's launch intent
    (`packageManager.getLaunchIntentForPackage`) with the extras `OpenChat.EXTRA_CHAT` and
    `OpenChat.EXTRA_MESSAGE` (`OpenChat` in `:core:model`, the contract only); part 2 makes the shell open the
    chat at that message from them.
  - Close (Media3's stop command), a swipe of the paused notification, and `onTaskRemoved` stop the playback and
    `stopSelf()`; the note or the run ending does the same.
- **`VoiceModule.kt`:** Hilt bindings.

### Unsent voice notes (`VoiceDrafts`)

- Each recording lives in `filesDir/zapfast/outgoing/<draft id>/`: `recording.wav` and `note.bin`. That folder is not
  under item 13's `filesDir/uploads`, which is wiped at every start.
- `note.bin`, written to `note.tmp` and renamed: a version byte (1), the chat id, a quote flag and quote id, the
  seconds (−1 while recording), the 64-byte waveform (empty while recording) and the creation time, through
  `DataOutputStream`. It is written when recording starts and again when it stops.
- **At start** (`VoiceDrafts.restore()`, called by `UploadRepository`'s `init` before anything else): a folder with
  a readable `note.bin` becomes a `PendingUpload` of kind `Voice` in `Failed(Interrupted)` ("Not sent", Retry and
  Delete, AC-20); its seconds and waveform are read from the recording when `note.bin` has none (one pass over the
  file, 64 slices). Any other folder or file in `outgoing` is deleted (AC-21).
- **Deleting:** a draft's folder is deleted when it is sent, discarded, or failed and deleted; and all of `outgoing`
  when the link ends.

### Voice notes in the queue (`UploadRepository`, item 13's file)

- **`fun sendVoice(send: VoiceSend)`** adds a `PendingUpload` of kind `Voice` in `Waiting`, with the recording's path,
  seconds and `VoiceFacts(waveform, played = false)`, at the end of the list, as any other item (spec "One at a time,
  in order").
- **Its turn** skips preparation: it calls `bridge.sendVoice(id, chat, path, quoteId)`. A `Result` failure ends the
  item as `Failed(Unreadable)`. Then `Stored`, `Sent` and `Failed` follow item 13's rules; on `Sent` the draft's
  folder is deleted.
- **Retry** sends the same recording again as a new item, as item 13's Retry does; a `QuoteUnavailable` on a retry
  goes once more without the reply. **Delete** deletes the draft.
- **No cancel** once the item has gone to the core (no gate, fork requirement 5); a waiting voice note leaves at once.

### Logging

- No new log line in Kotlin holds audio, a path, a file name, a chat id, a chat name, a message id or a waveform;
  the draft id and the upload id may be logged.
- `toString` of `VoiceFacts`, `VoiceSend`, `Playable`, `VoicePlayback` and `RecorderState` hides them (tested).
- The bridge's `Debug` arms hide them (tested), and the core's new code logs none of them (fork requirement 6).

### Order of work

1. **The fork change** (the owner, from their computer): "Fork requirements", with its tests, in item 13's fork
   pull request or after it; `cargo test --locked --no-default-features --features core` in `core/zapfast`.
2. **`feature/voice-bridge`:** move the submodule pointer to the fork's merge; "Bridge contract" with its tests; the
   model's changes; `CoreBridge`, `RealCoreBridge`, the mappers, `FakeCoreBridge` and their tests. Checks: the core
   build, the Rust checks, then `:core:bridge` and `:core:model` first, then everything. The bubbles still draw
   voice notes as today's labelled bubble until part 2.
3. **`feature/voice-engine`,** in this order, each leaving the build green: `AutoDownload` and `MediaRepository`;
   `VoiceDrafts`; the queue's voice items; the `:core:voice` module with `AppSound`, `SoundFocus`, `VoicePlayer`,
   `VoiceRun`, `EarpieceRouter`, `VoiceRecorder` and `VoicePlaybackService`; the manifest; the device tests through
   `scripts/phone-tests.ps1`; the TRD lines, the system reviews and `CLAUDE.md`. Nothing on screen records or plays
   yet.
4. **Part 2** (after steps 3a and 3b merge): written into this plan, agreed, then built on `feature/voice-screens`.

### Risks

- **The fork change touches the send path of every voice note:** the desktop paths keep `caller: None` and their
  tests pass unchanged (fork requirement 7). Riskiest step: 1.
- **Memory on a 15-minute note:** the bridge holds the samples (about 170 MB as `f32`) while the core encodes them
  (spec "Risks and limits"); `voice_file::read` reads straight into one `Vec` sized from the file. Measured on both
  phones in AC-24; if either stops, the note is capped lower in a revision, with the owner's word.
- **The earpiece switch** rebuilds the audio track, a short gap at each switch; heard by hand on both phones (AC-7).
- **The media service on battery savers:** the OnePlus and the Moto may stop it; checked by hand (AC-9). The
  playback still stops cleanly, since the service only follows the player.
- **A run in the background downloads notes:** only through `backgroundDownload`, which refuses roaming and Data
  Saver; tested (AC-9).
- **A kill while recording:** at most one flush (20 blocks, 1 s) of audio is lost, and the stale header is read by
  `voice_file::read` to the end of the file (tested).

### Proof

Parts 1 and 2 together; the rows marked part 2 are written out when part 2 is planned.

| Criterion | Shown by |
|---|---|
| AC-1 | part 2: screenshot tests of the bubbles; `WaveformBarsTest` (64 to 28, empty to even bars) now |
| AC-2 | `VoicePlayerTest` (play, pause, seek, end; a deleted note stops) on a fake player; part 2: UI tests; hands-on |
| AC-3 | `VoiceSpeedTest` (next, mapping); `voice_speed_maps_both_ways`; part 2: UI test; hands-on |
| AC-4 | `VoicePlayerTest.marksAnUnplayedNoteOnce` on the fake core; `voice_and_audio_content_maps` (played); hands-on |
| AC-5 | `VoiceRunTest` (order, passes played and own, stops at a text and at an audio file, crosses senders) |
| AC-6 | `AutoDownloadTest` (voice on metered, audio not); `MediaRepositoryTest.backgroundDownloadRefusesRoamingAndDataSaver`; hands-on |
| AC-7 | `EarpieceRouterTest` (near and far, headset present) on Robolectric's sensor and audio shadows; hands-on on the OnePlus and the Moto |
| AC-8 | part 2: UI tests and the card's screenshot test |
| AC-9 | `VoicePlaybackServiceTest` (metadata, session activity, stop on close, swipe and task removed) on Robolectric; `VoiceRunTest.goesOnInTheBackground`; hands-on on both phones |
| AC-10 | `VoiceRecorderTest.tooShortIsNotSent` with a fake clock; part 2: UI tests; hands-on in "You" |
| AC-11 | part 2: UI tests; haptics by hand |
| AC-12 | `VoiceRecorderTest` (pause, resume adds, discard deletes); part 2: UI tests; hands-on |
| AC-13 | `VoiceRecorderTest.stopsAtFifteenMinutes` with a fake clock |
| AC-14 | `VoiceRecorderTest` (focus loss, silenced, background pause it); hands-on |
| AC-15 | part 2: UI test |
| AC-16 | part 2: UI tests with a permission fake; hands-on |
| AC-17 | `UploadRepositoryTest` (voice waits its turn, waits for the connection, sends, fails with each kind, retries) on the fake core; fork tests; part 2: screenshot tests |
| AC-18 | `UploadRepositoryTest.voiceCarriesTheReply`; part 2: view model test; hands-on in "You" |
| AC-19 | `SoundFocusTest` (loss pauses, no resume, noisy pauses); `AppSoundTest`; hands-on |
| AC-20 | `VoiceDraftsTest` (restored as Not sent, a recording cut short restored with its length); `reads_a_recording_with_a_stale_size`; hands-on in "You" |
| AC-21 | `VoiceDraftsTest` (deleted after send, discard, delete, unlink; strays deleted at start) |
| AC-22 | part 2: screenshot tests (RTL, large text), UI tests, TalkBack by hand |
| AC-23 | `toString` tests; `debug_hides_voice_fields`; logcat on the phone |
| AC-24 | hands-on: a 15-minute note in "You" on the OnePlus and the Moto, received and played on the primary phone |

Commands: `cargo test --locked --no-default-features --features core` in `core/zapfast`; the Rust checks of
`rust/zapfast-ffi`; `./gradlew :core:voice:testDebugUnitTest :core:data:testDebugUnitTest
:core:bridge:testDebugUnitTest :core:model:testDebugUnitTest`, then `./gradlew check`; the device tests through
`scripts/phone-tests.ps1`. Hands-on: only in "You" and the contact chat the owner named (intent question 6), on the
OnePlus and the Moto, and back: each test note deleted for everyone.

### Part 2 (written after steps 3a and 3b merge)

It will hold, for the screens on step 3a's conversation and composer and step 3b's shell:
- the voice note bubble and the audio row on `WaveformSeekBar` and `Waveform.bars`, the speed chip, the unplayed dot,
  the download states, and their spoken labels;
- the mic (`micAvailable = true` in `feature/conversation`'s `Composer.kt` 86), the hold, slide and lock gestures
  (cancel at 30 % of the width, lock at 80 dp up, TRD §7.5), the haptics, the tip, the permission request and its
  snackbars, the double tap under TalkBack;
- the recording panel, the preview on `VoicePlayer`, the "Discard voice message?" dialog on back and on leaving;
- voice notes' upload bubbles from `UploadRepository.uploads`, Retry and Delete in their menu;
- `InlinePlayers` claiming `AppSound` and stopping on another owner;
- the shell opening `OpenChat`'s extras at that message;
- the player card above the nav bar (`FloatingOngoingCard`), its tap opening the chat at that message, and "When step 3b is
  late" if it is;
- the screenshots against DESIGN Conv, VoiceRec and Updates, with the departures the spec names, for the owner's
  approval (DESIGN §13).

### Rejected alternatives

- **Passing the samples across the bridge** (`FfiCommand::SendVoice` with a list of floats): 15 minutes is 43 million
  numbers through UniFFI; TRD T-10 chose the file.
- **Encoding Opus in the app:** the core already encodes and works out the waveform; a second encoder is more code
  and another library (spec "Alternatives considered").
- **Matching the app's voice note to the new own message by chat and time:** the primary phone can send one at the
  same moment; only the caller is exact.
- **A separate queue for voice notes:** the spec keeps one order for every upload; item 13's queue already has it.
- **Media3's own audio focus:** it would resume after a short loss, which the spec forbids.
- **Keeping unsent voice notes in the core:** the core keeps text drafts only, and the recording is the app's file.
- **`kotlinx-serialization` for `note.bin`:** the app has no serialization library; seven fields in a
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
   is agreed. **Answer:** yes (owner, 2026-12-22).

## Decided while building

None.
