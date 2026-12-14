//! Attachment downloads as the app sees them (change 019). The core's failure text never crosses the bridge: it is
//! sorted into a kind here.

use crate::api::FfiDownloadFailure;

/// The kind of a failed download. Until the fork names its failure texts (plan 019, fork requirement 3) every
/// failure is `Other`.
pub(crate) fn failure(_text: &str) -> FfiDownloadFailure {
    FfiDownloadFailure::Other
}
