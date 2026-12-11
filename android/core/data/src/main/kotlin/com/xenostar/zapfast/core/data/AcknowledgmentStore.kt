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
 * Whether the owner ticked Welcome's acknowledgment and tapped Get started (change 007). Until then nothing reaches
 * WhatsApp. Kept until the app's data is cleared; never cleared by an unlink. No secret.
 */
interface AcknowledgmentStore {
    val acknowledged: Flow<Boolean>

    suspend fun isAcknowledged(): Boolean

    suspend fun acknowledge()
}

/** The flag in `filesDir/datastore/onboarding.pb`, one byte like `connection.pb`. */
@Singleton
class DataStoreAcknowledgmentStore
@Inject
constructor(@param:ApplicationContext private val context: Context) :
    AcknowledgmentStore {
    private val store: DataStore<Boolean> =
        DataStoreFactory.create(
            serializer = FlagSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { false },
            produceFile = { context.dataStoreFile("onboarding.pb") }
        )

    /** A file that cannot be read counts as "not acknowledged": Welcome shows again, and nothing breaks. */
    override val acknowledged: Flow<Boolean> =
        store.data.catch { error ->
            if (error !is IOException) throw error
            Log.w(TAG, "the acknowledgment could not be read: ${error.javaClass.simpleName}")
            emit(false)
        }

    override suspend fun isAcknowledged(): Boolean = acknowledged.first()

    override suspend fun acknowledge() {
        try {
            store.updateData { true }
        } catch (error: IOException) {
            Log.w(TAG, "the acknowledgment could not be written: ${error.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "zapfast"
    }
}
