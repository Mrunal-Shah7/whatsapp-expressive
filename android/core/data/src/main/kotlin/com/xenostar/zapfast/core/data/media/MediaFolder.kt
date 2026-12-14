package com.xenostar.zapfast.core.data.media

/**
 * Where the core saves attachments, under the app's cache folder: `CoreLauncher` gives the core `cacheDir/zapfast` as
 * its cache root, and its only account is the first (`core.rs`, `AccountId::first()`; `paths.rs`, `media_cache_dir`).
 * `media_paths.xml` names the same folder for the file provider.
 */
object MediaFolder {
    const val RELATIVE = "zapfast/accounts/1/media"
}
