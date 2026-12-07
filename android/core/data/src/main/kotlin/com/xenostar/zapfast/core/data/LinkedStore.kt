package com.xenostar.zapfast.core.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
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

/** The linked flag in `filesDir/datastore/connection.pb` (TRD T-19: a typed DataStore, no protobuf). */
@Singleton
class DataStoreLinkedStore
@Inject
constructor(@param:ApplicationContext private val context: Context) : LinkedStore {
    private val store: DataStore<Boolean> =
        DataStoreFactory.create(
            serializer = FlagSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { false },
            produceFile = { context.dataStoreFile("connection.pb") }
        )

    /** A file that cannot be read counts as "not linked", so the service never crashes on it (change 006 review). */
    override val linked: Flow<Boolean> =
        store.data.catch { error ->
            if (error !is IOException) throw error
            Log.w(TAG, "the linked flag could not be read: ${error.javaClass.simpleName}")
            emit(false)
        }

    override suspend fun isLinked(): Boolean = linked.first()

    override suspend fun setLinked(linked: Boolean) {
        try {
            store.updateData { current -> if (current == linked) current else linked }
        } catch (error: IOException) {
            Log.w(TAG, "the linked flag could not be written: ${error.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "zapfast"
    }
}
