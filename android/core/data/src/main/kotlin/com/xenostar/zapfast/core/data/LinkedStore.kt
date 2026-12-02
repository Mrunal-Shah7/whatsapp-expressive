package com.xenostar.zapfast.core.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Whether the account is linked, remembered across restarts so the connection service knows whether to run at boot
 * (spec 006, "What ZapFast remembers"). Set on `Connected`; cleared on `Unlinked` or `LoggedOut`. No secret.
 */
interface LinkedStore {
    val linked: Flow<Boolean>

    suspend fun isLinked(): Boolean

    suspend fun setLinked(linked: Boolean)
}

/** One byte: 1 linked, 0 not. Anything else is corrupt and reads as not linked. */
internal object LinkedSerializer : Serializer<Boolean> {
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

/** The linked flag in `filesDir/datastore/connection.pb` (TRD T-19: a typed DataStore, no protobuf). */
@Singleton
class DataStoreLinkedStore
@Inject
constructor(@param:ApplicationContext private val context: Context) : LinkedStore {
    private val store: DataStore<Boolean> =
        DataStoreFactory.create(
            serializer = LinkedSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { false },
            produceFile = { context.dataStoreFile("connection.pb") }
        )

    override val linked: Flow<Boolean> = store.data

    override suspend fun isLinked(): Boolean = store.data.first()

    override suspend fun setLinked(linked: Boolean) {
        store.updateData { current -> if (current == linked) current else linked }
    }
}
