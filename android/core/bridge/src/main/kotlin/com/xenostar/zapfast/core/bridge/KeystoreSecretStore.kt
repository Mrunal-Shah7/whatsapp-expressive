package com.xenostar.zapfast.core.bridge

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import uniffi.zapfast_ffi.FfiException
import uniffi.zapfast_ffi.SecretStore

/**
 * The core's secrets (the archive key), each encrypted with the Keystore key [keyAlias] and kept in
 * `keysDir/<service>-<user>.enc` as a 12-byte IV followed by the ciphertext (TRD §12.2).
 *
 * The core makes the archive key; this only keeps it. The Keystore key is created by [set] alone, so reading a
 * missing or lost key writes nothing. Nothing here throws to Rust except [FfiException]; `get` answers `null` for
 * anything it cannot read, and the core then refuses to open an existing archive.
 */
class KeystoreSecretStore(private val keysDir: File, private val keyAlias: String) : SecretStore {
    override fun get(service: String, user: String): ByteArray? = try {
        val file = fileFor(service, user)
        val key = existingKey()
        if (!file.isFile || key == null) {
            null
        } else {
            val bytes = file.readBytes()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)
        }
    } catch (@Suppress("TooGenericExceptionCaught") error: Throwable) {
        Log.w(LOG_TAG, "A stored secret could not be read: ${error.javaClass.simpleName}")
        null
    }

    override fun set(service: String, user: String, secret: ByteArray) {
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, existingKey() ?: createKey())
            val sealed = cipher.iv + cipher.doFinal(secret)
            keysDir.mkdirs()
            val target = fileFor(service, user)
            val temporary = File(keysDir, "${target.name}.tmp")
            // On disk before the rename: this file is the only copy of the archive key.
            java.io.FileOutputStream(temporary).use { out ->
                out.write(sealed)
                out.fd.sync()
            }
            if (!temporary.renameTo(target)) {
                temporary.delete()
                throw java.io.IOException("could not replace the stored secret")
            }
        } catch (error: FfiException) {
            throw error
        } catch (@Suppress("TooGenericExceptionCaught") error: Throwable) {
            throw FfiException.Io("Could not store a secret: ${error.javaClass.simpleName}").apply { initCause(error) }
        }
    }

    override fun delete(service: String, user: String) {
        try {
            val file = fileFor(service, user)
            if (file.exists() && !file.delete()) {
                throw java.io.IOException("could not delete the stored secret")
            }
        } catch (@Suppress("TooGenericExceptionCaught") error: Throwable) {
            throw FfiException.Io("Could not delete a secret: ${error.javaClass.simpleName}").apply { initCause(error) }
        }
    }

    /** Removes the Keystore key itself; for tests. */
    fun deleteKey() {
        keyStore().deleteEntry(keyAlias)
    }

    private fun fileFor(service: String, user: String): File = File(keysDir, "${safe(service)}-${safe(user)}.enc")

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun existingKey(): SecretKey? = keyStore().getKey(keyAlias, null) as SecretKey?

    private fun createKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec
                .Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                // The core must start after boot without the person present (TRD §12.2).
                .setUserAuthenticationRequired(false)
                .setUnlockedDeviceRequired(false)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val LOG_TAG = "zapfast"

        fun safe(part: String): String = part.replace(Regex("[^A-Za-z0-9._-]"), "_")
    }
}
