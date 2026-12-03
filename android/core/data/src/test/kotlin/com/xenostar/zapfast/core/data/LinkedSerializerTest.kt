package com.xenostar.zapfast.core.data

import androidx.datastore.core.CorruptionException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The linked flag's file format (spec 006, "What ZapFast remembers"). */
class LinkedSerializerTest {
    private suspend fun read(vararg bytes: Int) =
        LinkedSerializer.readFrom(ByteArrayInputStream(ByteArray(bytes.size) { bytes[it].toByte() }))

    @Test
    fun oneByteReadsAsLinkedOrNot() = runTest {
        assertTrue(read(1))
        assertFalse(read(0))
    }

    @Test(expected = CorruptionException::class)
    fun anEmptyFileIsCorrupt() = runTest {
        read()
    }

    @Test(expected = CorruptionException::class)
    fun twoBytesAreCorrupt() = runTest {
        read(1, 1)
    }

    @Test(expected = CorruptionException::class)
    fun anotherByteIsCorrupt() = runTest {
        read(2)
    }

    @Test
    fun writeThenReadRoundTrips() = runTest {
        for (value in listOf(true, false)) {
            val out = ByteArrayOutputStream()
            LinkedSerializer.writeTo(value, out)
            assertEquals(1, out.size())
            assertEquals(value, LinkedSerializer.readFrom(ByteArrayInputStream(out.toByteArray())))
        }
    }

    @Test
    fun theDefaultIsNotLinked() {
        assertFalse(LinkedSerializer.defaultValue)
    }
}
