package com.xenostar.zapfast.core.model

import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PairingTest {
    @Test
    fun textFormsHideThePayloadAndTheCode() {
        val status = LinkStatus.Unlinked(PairingQr("qr-payload", 20.seconds), PairingCode("ABCD1234", null))
        val printed = status.toString()
        assertFalse(printed, printed.contains("qr-payload"))
        assertFalse(printed, printed.contains("ABCD1234"))
    }

    @Test
    fun equalityUsesEveryField() {
        assertEquals(PairingCode("ABCD1234", 180.seconds), PairingCode("ABCD1234", 180.seconds))
        assertNotEquals(PairingCode("ABCD1234", 180.seconds), PairingCode("ABCD1234", null))
        assertEquals(PairingQr("a", null), PairingQr("a", null))
        assertNotEquals(PairingQr("a", null), PairingQr("b", null))
    }
}
