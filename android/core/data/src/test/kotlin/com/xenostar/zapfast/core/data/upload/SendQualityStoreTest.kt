package com.xenostar.zapfast.core.data.upload

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** AC-2 (spec 028): the HD switch is off at first and stays as it is put. */
@RunWith(AndroidJUnit4::class)
class SendQualityStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun offAtFirstThenKept() = runBlocking {
        val file = File(folder.root, "send-quality.pb")
        val store = DataStoreSendQualityStore { file }
        assertFalse(store.hd.first())
        store.setHd(true)
        assertTrue(store.hd.first())
        // What another run of the app finds: a store may be open only once, so on a copy.
        val later = file.copyTo(File(folder.root, "later.pb"))
        assertTrue(DataStoreSendQualityStore { later }.hd.first())
    }

    @Test
    fun whatCannotBeReadIsOff() = runBlocking {
        val broken = File(folder.root, "broken.pb").apply { writeBytes(byteArrayOf(9, 9, 9)) }
        assertFalse(DataStoreSendQualityStore { broken }.hd.first())
        // A folder in its place: not a broken file but one that cannot be opened.
        val folder = File(folder.root, "folder.pb").apply { mkdirs() }
        assertFalse(DataStoreSendQualityStore { folder }.hd.first())
    }
}
