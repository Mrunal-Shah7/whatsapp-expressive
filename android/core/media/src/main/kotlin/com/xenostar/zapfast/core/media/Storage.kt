package com.xenostar.zapfast.core.media

import android.os.StatFs
import android.system.ErrnoException
import android.system.OsConstants
import java.io.File
import java.io.IOException

/** Left free after writing, so that ZapFast's archive can still be written. */
private const val SPARE_BYTES = 10L * 1024 * 1024

/** The phone's free storage; a test gives its own. */
internal fun interface FreeSpace {
    fun bytes(folder: File): Long

    companion object {
        val Phone = FreeSpace { StatFs(it.path).availableBytes }
    }
}

internal fun FreeSpace.holds(bytes: Long, folder: File): Boolean = bytes(folder) - SPARE_BYTES >= bytes

/** Whether writing failed because the storage is full. */
fun IOException.isStorageFull(): Boolean =
    generateSequence<Throwable>(this) { it.cause }.any { it is ErrnoException && it.errno == OsConstants.ENOSPC }

internal fun IOException.asFailure(): PrepareResult.Failed =
    PrepareResult.Failed(if (isStorageFull()) PrepareFailure.StorageFull else PrepareFailure.Unreadable)
