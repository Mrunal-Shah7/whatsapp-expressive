package com.xenostar.zapfast.core.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import java.io.InputStream
import java.io.OutputStream

/** One byte: 1 set, 0 not. Anything else is corrupt and reads as not set (the linked and acknowledged flags). */
internal object FlagSerializer : Serializer<Boolean> {
    override val defaultValue = false

    override suspend fun readFrom(input: InputStream): Boolean {
        val bytes = input.readBytes()
        if (bytes.size != 1) throw CorruptionException("expected one byte, found ${bytes.size}")
        return when (bytes[0].toInt()) {
            1 -> true
            0 -> false
            else -> throw CorruptionException("unexpected byte ${bytes[0]}")
        }
    }

    override suspend fun writeTo(t: Boolean, output: OutputStream) {
        output.write(if (t) 1 else 0)
    }
}
