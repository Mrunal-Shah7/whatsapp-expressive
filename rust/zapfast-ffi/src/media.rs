//! Attachment downloads and the viewer's album as the app sees them (change 019). The core's failure text never
//! crosses the bridge: it is sorted into a kind here.

use zapfast::model::{MediaItem, DOWNLOAD_CANCELLED, MEDIA_UNAVAILABLE, STORAGE_FULL};

use crate::api::{FfiAlbumItem, FfiDownloadFailure};

/// The kind of a failed download, from the core's failure text.
pub(crate) fn failure(text: &str) -> FfiDownloadFailure {
    match text {
        MEDIA_UNAVAILABLE => FfiDownloadFailure::Unavailable,
        DOWNLOAD_CANCELLED => FfiDownloadFailure::Cancelled,
        STORAGE_FULL => FfiDownloadFailure::StorageFull,
        _ => FfiDownloadFailure::Other,
    }
}

/// An album item the viewer pages through; `None` for a card picture, a round video or any picture of an
/// interactive message, which the viewer does not show (spec 019, AC-13).
pub(crate) fn album_item(item: MediaItem) -> Option<FfiAlbumItem> {
    if item.card.is_some() || item.note || item.interactive {
        return None;
    }
    Some(FfiAlbumItem {
        id: item.id,
        time_ms: item.timestamp.saturating_mul(1000),
        video: item.video,
        path: item.path.map(|path| path.to_string_lossy().into_owned()),
        preview: item.thumbnail,
        sender: item.sender,
        from_me: item.from_me,
        caption: item.caption,
        width: item.width,
        height: item.height,
        seconds: item.seconds,
        size: item.size,
        mime: item.mime,
    })
}
