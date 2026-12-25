package com.xenostar.zapfast.core.data.upload

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.xenostar.zapfast.core.data.FlagSerializer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/** "Send photos and videos in HD" (spec 028): one switch for every chat, kept across restarts; off at first. */
interface SendQualityStore {
    val hd: Flow<Boolean>

    suspend fun setHd(on: Boolean)
}

/** The switch in `filesDir/datastore/send-quality.pb` (TRD T-19: a typed DataStore, no protobuf). */
@Singleton
class DataStoreSendQualityStore internal constructor(file: () -> File) : SendQualityStore {
    @Inject
    constructor(@ApplicationContext context: Context) : this({ context.dataStoreFile("send-quality.pb") })

    private val store: DataStore<Boolean> =
        DataStoreFactory.create(
            serializer = FlagSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { false },
            produceFile = file
        )

    /** A file that cannot be read counts as off. */
    override val hd: Flow<Boolean> =
        store.data.catch { error ->
            if (error !is IOException) throw error
            Log.w(TAG, "the HD switch could not be read: ${error.javaClass.simpleName}")
            emit(false)
        }

    override suspend fun setHd(on: Boolean) {
        try {
            store.updateData { on }
        } catch (error: IOException) {
            Log.w(TAG, "the HD switch could not be written: ${error.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "zapfast"
    }
}
