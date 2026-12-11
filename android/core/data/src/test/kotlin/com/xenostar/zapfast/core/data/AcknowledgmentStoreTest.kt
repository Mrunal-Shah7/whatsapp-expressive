package com.xenostar.zapfast.core.data

import android.content.Context
import androidx.datastore.dataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Welcome's acknowledgment survives restarts and never breaks the app (change 007, AC-2). */
@RunWith(AndroidJUnit4::class)
class AcknowledgmentStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun anAbsentFileIsNotAcknowledged() = runTest {
        assertFalse(DataStoreAcknowledgmentStore(context).isAcknowledged())
    }

    @Test
    fun acknowledgingIsRemembered() = runTest {
        val store = DataStoreAcknowledgmentStore(context)
        store.acknowledge()
        assertTrue(store.isAcknowledged())
        assertTrue(context.dataStoreFile("onboarding.pb").readBytes().contentEquals(byteArrayOf(1)))
    }

    @Test
    fun aCorruptFileIsNotAcknowledged() = runTest {
        val file = context.dataStoreFile("onboarding.pb")
        file.parentFile?.mkdirs()
        file.writeBytes(byteArrayOf(7, 7))
        assertFalse(DataStoreAcknowledgmentStore(context).isAcknowledged())
    }
}
