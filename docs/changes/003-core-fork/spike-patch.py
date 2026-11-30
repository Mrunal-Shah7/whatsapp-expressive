#!/usr/bin/env python3
"""Spike only: apply the core-only gating to the scratch worktree. Run from the worktree root."""
import re
import sys

GATE = '#[cfg(feature = "desktop")]'
CORE = '#[cfg(not(feature = "desktop"))]'
log = []


def read(path):
    return open(path, encoding="utf-8").read()


def write(path, text):
    open(path, "w", encoding="utf-8").write(text)


def gate_lines(path, patterns, attr=GATE, only_arms=False, first=False):
    """Put `attr` (same indent) on the line before each line matching one of `patterns`."""
    lines = read(path).split("\n")
    out = []
    hits = {p: 0 for p in patterns}
    for line in lines:
        for p in patterns:
            if re.search(p, line) and (not only_arms or "=>" in line or line.rstrip().endswith("{")):
                if first and hits[p]:
                    continue
                indent = re.match(r"\s*", line).group(0)
                if not (out and out[-1].strip() == attr):
                    out.append(indent + attr)
                hits[p] += 1
                break
        out.append(line)
    write(path, "\n".join(out))
    for p, n in hits.items():
        log.append(f"{path}: {p!r} x{n}")
        if n == 0:
            print("NO MATCH", path, p)


def replace(path, old, new, count=1):
    text = read(path)
    if old not in text:
        print("NO MATCH", path, old[:60])
        return
    write(path, text.replace(old, new, count))
    log.append(f"{path}: replaced {old[:50]!r}")


# Cargo: egui's serde came through eframe's persistence feature.
replace("Cargo.toml", 'egui = { version = "0.37.0", features = ["monochrome_emoji_fonts"] }',
        'egui = { version = "0.37.0", features = ["monochrome_emoji_fonts", "serde"] }')

# lib.rs: shared items, the core-only stand-ins.
replace("src/lib.rs", "pub mod settings;\n", "pub mod settings;\npub mod shared;\n")
replace("src/lib.rs", "//! ZapFast internals exposed for diagnostics and tests.\n",
        "//! ZapFast internals exposed for diagnostics and tests.\n\n// Helpers only the window calls.\n"
        "#![cfg_attr(not(feature = \"desktop\"), allow(dead_code))]\n")
replace("src/lib.rs", '#[cfg(feature = "desktop")]\npub mod app;\n',
        '#[cfg(feature = "desktop")]\npub mod app;\n' + CORE + '\n#[path = "app_core.rs"]\npub mod app;\n')
replace("src/lib.rs", "pub mod backend;\n", "pub mod backend;\n" + CORE + "\nmod core_waker;\n")

write("src/shared.rs", '''//! What the window and the backend both name. It lives outside `app` so that
//! the core-only build, which has no window, has it too.

use std::path::Path;

/// Messages loaded per page of a chat's history.
pub const PAGE: usize = 60;

/// What names a staged attachment. It is handed out when the attachment is
/// staged and never changes afterwards, so work that finishes later can say
/// which attachment it belongs to instead of which place in the strip it sat
/// in when the work started.
pub type AttachmentId = u64;

#[derive(Clone, Debug, PartialEq, Eq)]
/// A display-name mention selected in the composer and captured with a send.
pub struct ComposerMention {
    pub(crate) id: String,
    pub(crate) name: String,
}

/// Whether a file can go as a view-once photo: JPEG, PNG or WebP.
pub fn is_view_once_photo_file(path: &Path) -> bool {
    mime_guess2::from_path(path)
        .first_raw()
        .is_some_and(|mime| matches!(mime, "image/jpeg" | "image/png" | "image/webp"))
}
''')
write("src/app_core.rs", '''//! The core-only build's `app`: only what the backend and the model name
//! through it. The desktop build's `app` re-exports the same items.

pub use crate::shared::{AttachmentId, ComposerMention, PAGE};

/// Attachments are staged by the embedding app, not here.
pub enum Pending {}

impl Pending {
    pub fn is_view_once_photo_file(path: &std::path::Path) -> bool {
        crate::shared::is_view_once_photo_file(path)
    }
}
''')
write("src/core_waker.rs", '''//! The core-only build's [`Waker`]: the embedding app says how to wake it.

use std::sync::Arc;

/// Wakes whoever reads the backend's events. Without a callback, waking does
/// nothing, as the desktop's does with no window.
#[derive(Clone, Default)]
pub struct Waker {
    wake: Option<Arc<dyn Fn() + Send + Sync>>,
}

impl Waker {
    pub fn new(wake: impl Fn() + Send + Sync + 'static) -> Self {
        Self { wake: Some(Arc::new(wake)) }
    }

    pub fn wake(&self) {
        if let Some(wake) = &self.wake {
            wake();
        }
    }
}

impl std::fmt::Debug for Waker {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("Waker").field("set", &self.wake.is_some()).finish()
    }
}
''')

# app.rs: the moved items come back through re-exports.
replace("src/app.rs", "pub const PAGE: usize = 60;", "pub use crate::shared::PAGE;")
replace("src/app.rs", "pub type AttachmentId = u64;", "pub use crate::shared::AttachmentId;")
replace("src/app.rs", '''#[derive(Clone, Debug, PartialEq, Eq)]
/// A display-name mention selected in the composer and captured with a send.
pub struct ComposerMention {
    id: String,
    name: String,
}''', "pub use crate::shared::ComposerMention;")
replace("src/app.rs", '''    pub fn is_view_once_photo_file(path: &std::path::Path) -> bool {
        mime_guess2::from_path(path)
            .first_raw()
            .is_some_and(|mime| matches!(mime, "image/jpeg" | "image/png" | "image/webp"))
    }''', '''    pub fn is_view_once_photo_file(path: &std::path::Path) -> bool {
        crate::shared::is_view_once_photo_file(path)
    }''')

# backend.rs: Waker, desktop-only commands and events.
replace("src/backend.rs", "pub use fastframe_shell::Waker;",
        GATE + "\npub use fastframe_shell::Waker;\n" + CORE + "\npub use crate::core_waker::Waker;")
DESKTOP_COMMANDS = ["PickFiles", "PickStickerArchive", "PickNotificationSound", "PickChatSound", "PickDownloadFolder",
                    "PickWallpaperImage", "PickProfilePicture", "PickGroupPicture", "PickNewGroupPicture", "OpenLog",
                    "PickStickerPicture", "SaveAttachmentAs", "SaveAttachments", "ExportChat",
                    "CheckForUpdates", "InspectUpdate", "DownloadUpdate", "InstallUpdate"]
DESKTOP_EVENTS = ["UpdateAvailable", "UpdateSupport", "UpdateProgress", "UpdateDownloaded", "UpdateInstalling"]
gate_lines("src/backend.rs", [rf"^    {n}\b" for n in DESKTOP_COMMANDS + DESKTOP_EVENTS])
gate_lines("src/backend/worker.rs", [rf"^\s+Command::{n}\b" for n in DESKTOP_COMMANDS], only_arms=True)
gate_lines("src/backend/worker/new_group.rs", [r"fn pick_new_group_picture\("])
gate_lines("src/backend/worker/chat_export.rs", [r"^    pub\(super\) async fn begin_chat_export\("])

# model, app_lock: UI-only variants.
gate_lines("src/model.rs", [r"^\s+MessageCursor\(crate::ui::list_nav::Step\),"])
gate_lines("src/app_lock.rs", [r"^\s+Message\(crate::notify::NotificationTarget\),"])

# theme: window chrome.
replace("src/theme.rs", "if self.vibrant() && crate::backdrop::active() {", "if self.vibrant() && backdrop_active() {")
replace("src/theme.rs", "pub fn install(ctx: &egui::Context) {", '''/// Whether the desktop shows through the window; never without a window.
fn backdrop_active() -> bool {
    #[cfg(feature = "desktop")]
    return crate::backdrop::active();
    #[cfg(not(feature = "desktop"))]
    false
}

pub fn install(ctx: &egui::Context) {''')
gate_lines("src/theme.rs", [r"^    fastframe_titlebar::install\(ctx\);", r"^pub fn traffic_light_inset\(", r"^pub fn drawn_titlebar\(",
                            r"^pub fn caption_footprint\(", r"^pub fn preview_titlebar\(", r"^pub fn chrome_in_headers\("])

# paths, settings, util.
gate_lines("src/paths.rs", [r"^    pub fn adopt_previous_names\("])
gate_lines("src/settings.rs", [r"^    pub fn window_geometry\(", r"^    pub fn set_window_geometry\("])
replace("src/util.rs", "    fn gnome() -> Option<bool> {", '''    #[cfg(not(feature = "desktop"))]
    fn gnome() -> Option<bool> {
        None
    }

    #[cfg(feature = "desktop")]
    fn gnome() -> Option<bool> {''')

# camera: Android has no backend here; the embedding app will supply frames later.
replace("src/camera.rs", '#[cfg(not(target_os = "linux"))]\nmod backend {',
        '''/// Android: no camera of its own. Frames will come from the embedding app;
/// until then a call finds none, as on a machine without a camera.
#[cfg(target_os = "android")]
mod backend {
    use super::{Mode, Pixel};

    pub fn list() -> Vec<(String, String)> {
        Vec::new()
    }

    pub enum Camera {}

    impl Camera {
        pub fn open(_id: &str, _budget: (usize, usize), _fps: u32) -> Result<Self, String> {
            Err("This device has no camera ZapFast can open".to_owned())
        }

        pub fn mode(&self) -> Mode {
            match *self {}
        }

        pub fn read<R>(
            &mut self,
            _convert: impl FnOnce(Pixel, &[u8], usize, usize, usize) -> R,
        ) -> Result<R, String> {
            match *self {}
        }

        pub fn stop(&mut self) {
            match *self {}
        }
    }
}

#[cfg(not(any(target_os = "linux", target_os = "android")))]
mod backend {''')

# encryption: the archive key's store in the core-only build is the one the embedder installed.
# Upstream's function stays as it is, desktop only; the core-only build has its own.
gate_lines("src/archive/encryption.rs", [r"^fn platform_store\(\)"])
replace("src/archive/encryption.rs", '#[cfg(feature = "desktop")]\nfn platform_store()', '''/// The store the embedding app installed through `keyring-core`. With none,
/// the archive does not open and no key is made.
#[cfg(not(feature = "desktop"))]
fn platform_store() -> Result<std::sync::Arc<dyn CredentialStoreApi>> {
    keyring_core::get_default_store()
        .map(|store| store as std::sync::Arc<dyn CredentialStoreApi>)
        .context("No secret store is installed for the archive key")
}

#[cfg(feature = "desktop")]
fn platform_store()''')

# Tests that need the window, the demo or the window geometry.
gate_lines("src/audio.rs", [r"fn a_stepped_recorder_records_without_asking_for_frames\("])
gate_lines("src/backend.rs", [r"^    pub\(crate\) fn attach_demo_window\("])
gate_lines("src/backend/worker/blocking.rs", [r"fn blocked_contact_mapping_never_exposes_a_locked_contact_between_events\("])
gate_lines("src/backend/worker/chat_export.rs",
           [r"fn withheld_exports_never_open_a_picker_and_stale_callbacks_leave_new_work_alone\("])
gate_lines("src/bidi.rs", [r"fn message_bubbles_follow_the_bidi_algorithm_on_every_row\("])
gate_lines("src/settings.rs", [r"fn the_window_geometry_defaults_to_unset\(",
                               r"fn the_window_geometry_round_trips_through_the_settings_file\("])
replace("src/theme.rs", '#[cfg(any(test, feature = "demo"))]\n    crate::ui::focus::name_button',
        '#[cfg(all(feature = "desktop", any(test, feature = "demo")))]\n    crate::ui::focus::name_button', count=2)
replace("Cargo.toml", "demo = []", 'demo = ["desktop"]')
replace("Cargo.toml", '[[test]]\nname = "macos_menu"',
        '[[test]]\nname = "packaging_macos"\nrequired-features = ["desktop"]\n\n[[test]]\nname = "update_flags"\n'
        'required-features = ["desktop"]\n\n[[test]]\nname = "macos_menu"\nrequired-features = ["desktop"]')

print("\n".join(log) if "-v" in sys.argv else f"{len(log)} edits")
