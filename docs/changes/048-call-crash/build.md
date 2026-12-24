# Build note: ZapFast crashed when a WhatsApp call came in (TR-078)

Branch `fix/call-crash`, from `main`; fork PR 8 (`3e08e3b`). Built 2026-12-24; merged as PR 135.

## Problem

Whenever someone called the owner on WhatsApp, ZapFast closed. Android restarted its service within a second or so, but the
open screen was lost. Seen during change 022's run on the phone; the phone kept the same crash from 2026-12-21 and
2026-12-22.

## Cause

When a call arrives, the core lists microphones, speakers and cameras for the desktop's call screen
(`src/backend/worker/calls.rs`, `emit_call_devices`). Its audio library, cpal, reaches Android through `ndk-context`, which
panics until the app hands it an Android context. Nothing does, and the core is built to abort on a panic (TRD §4.3).
TRD §4.4 took it that nothing reached this before items 14 and 25; an incoming call did.

## Change

- **Fork (`core/zapfast`):**
  - `src/audio.rs`: one gate, `ask_sound`, stands before every question to the sound system. On Android it lists no
    device and opens none, as `camera.rs` already does for cameras.
  - `src/audio/microphone.rs`, `src/audio/output.rs`, `src/call_audio.rs`: listing and opening go through it. The three
    places in `call_audio.rs` that listed speakers themselves now use one function.
  - Other systems behave as before.
- **This repository:** the submodule moves to that commit; no code of its own changes.
- **Docs:** system review 10.

## How it was checked

- **Commands** (fork, core-only, WSL): `cargo fmt --all --check` and `cargo clippy … -D warnings` clean; `cargo test`: 1,431
  passed, 0 failed. New test: `audio::tests::android_is_never_asked_for_a_sound_device`.
- **On the OnePlus, before and after:** a small program, not kept, that lists the call devices as an arriving call does. With
  the core at `f3e6f0b` it aborts with "android context was not initialized"; with the fix it prints empty lists and ends
  normally.
- **Hands-on** (OnePlus, release build signed with the debug key and compiled, the owner's account, 2026-12-24): with
  ZapFast open, the owner was called on WhatsApp twice. ZapFast's log shows both calls arrive and end, answered or ended
  elsewhere; the app kept the same process throughout, with no crash and no restart. Before the fix such a call closed it.
  The run's log has no name, number or chat id.
- Test data: none was created.

## Found while building

- TRD §4.4 still says nothing reaches cpal's Android backend before items 14 and 25. It was wrong; the TRD is the owner's to
  change.
- Item 25's plan (change 040) adds its audio seam in the same files. Until then the core refuses to place or answer a call on
  Android, because it finds no microphone; the app has no button for either yet.

## Not checked

- The desktop build with this change: by the fork's CI only, on Linux.
- A video or group call coming in, and a call while ZapFast is in the background or the phone is locked. The core lists the
  devices the same way for each.

## Way back

Revert the merge, which moves the submodule back. Nothing is stored.
