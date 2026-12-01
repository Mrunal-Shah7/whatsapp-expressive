package com.xenostar.zapfast.core.bridge

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.KeyStore
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The Keystore-backed store keeps, returns and deletes a secret without writing it in plain form (AC-5). */
@RunWith(AndroidJUnit4::class)
class KeystoreSecretStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var keysDir: File
    private lateinit var store: KeystoreSecretStore

    @Before
    fun setUp() {
        keysDir = File(context.cacheDir, "keys-${System.nanoTime()}")
        store = KeystoreSecretStore(keysDir, ALIAS)
        store.deleteKey()
    }

    @After
    fun tearDown() {
        store.deleteKey()
        keysDir.deleteRecursively()
    }

    @Test
    fun aSecretRoundTripsAndIsNotStoredInPlainForm() {
        val secret = ByteArray(32) { (it * 7 + 3).toByte() }
        store.set(SERVICE, USER, secret)
        assertArrayEquals(secret, store.get(SERVICE, USER))

        val files = keysDir.listFiles().orEmpty().filter { it.isFile }
        assertTrue(files.size == 1)
        assertFalse("the stored file holds the plain secret", files.single().readBytes().contains(secret))

        store.delete(SERVICE, USER)
        assertNull(store.get(SERVICE, USER))
    }

    @Test
    fun readingAMissingSecretCreatesNoKey() {
        assertNull(store.get(SERVICE, USER))
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        assertFalse(keyStore.containsAlias(ALIAS))
    }

    @Test
    fun aLostKeyReadsAsNothing() {
        store.set(SERVICE, USER, ByteArray(32) { 1 })
        store.deleteKey()
        assertNull(store.get(SERVICE, USER))
    }

    private fun ByteArray.contains(part: ByteArray): Boolean =
        (0..size - part.size).any { start -> part.indices.all { this[start + it] == part[it] } }

    private companion object {
        const val ALIAS = "zapfast_test_wrap"
        const val SERVICE = "rocks.zapfast.ZapFast"
        const val USER = "archive-test"
    }
}
