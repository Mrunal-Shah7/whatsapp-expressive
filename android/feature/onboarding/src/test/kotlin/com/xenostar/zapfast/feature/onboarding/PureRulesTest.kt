package com.xenostar.zapfast.feature.onboarding

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.xenostar.zapfast.feature.onboarding.link.qrMatrix
import com.xenostar.zapfast.feature.onboarding.permissions.CardState
import com.xenostar.zapfast.feature.onboarding.permissions.batteryCard
import com.xenostar.zapfast.feature.onboarding.permissions.notificationsCard
import com.xenostar.zapfast.feature.onboarding.sync.displayNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** AC-1, AC-3 (where the app opens) */
class OnboardingKeysTest {
    @Test
    fun notAcknowledgedOpensWelcome() = assertEquals(WelcomeKey, startKey(acknowledged = false, linked = false))

    @Test
    fun acknowledgedOpensLink() = assertEquals(LinkKey, startKey(acknowledged = true, linked = false))

    @Test
    fun linkedOpensTheChats() = assertEquals(MainKey, startKey(acknowledged = true, linked = true))

    @Test
    fun linkedWithoutAcknowledgmentOpensTheChats() =
        assertEquals(MainKey, startKey(acknowledged = false, linked = true))
}

/** AC-4, AC-5: the permission cards' forms. */
class PermissionsStateTest {
    @Test
    fun notificationsOnAndroid13AndLater() {
        assertEquals(CardState.Ask, notificationsCard(35, granted = false, enabled = false, deniedForGood = false))
        assertEquals(CardState.Allowed, notificationsCard(35, granted = true, enabled = true, deniedForGood = false))
        assertEquals(
            CardState.OpenSettings,
            notificationsCard(35, granted = false, enabled = false, deniedForGood = true)
        )
    }

    @Test
    fun notificationsOnAndroid12() {
        assertEquals(CardState.Allowed, notificationsCard(31, granted = false, enabled = true, deniedForGood = false))
        assertEquals(CardState.Ask, notificationsCard(32, granted = false, enabled = false, deniedForGood = false))
    }

    @Test
    fun battery() {
        assertEquals(CardState.Ask, batteryCard(exempt = false, declined = false))
        assertEquals(CardState.Declined, batteryCard(exempt = false, declined = true))
        assertEquals(CardState.Allowed, batteryCard(exempt = true, declined = true))
    }
}

/** AC-14: the number line on Syncing (the mock's fake numbers only). */
class DisplayNumberTest {
    @Test
    fun theEnteredCodeIsSetApart() = assertEquals("+1 5550001111", displayNumber("15550001111", "1"))

    @Test
    fun anotherCodeShowsTheDigits() = assertEquals("+15550001111", displayNumber("15550001111", "44"))

    @Test
    fun noEnteredCodeShowsTheDigits() = assertEquals("+15550001111", displayNumber("15550001111", null))

    @Test
    fun unknownIsNull() = assertNull(displayNumber(null, "1"))
}

/** AC-10: the QR decodes back to its payload. */
class QrMatrixTest {
    @Test
    fun theMatrixDecodesToThePayload() {
        val payload = "zapfast-screenshot-fixture,with-commas,and-more-text"
        val matrix = qrMatrix(payload)
        val quiet = 4
        val side = matrix.width + quiet * 2
        val pixels = IntArray(side * side) { WHITE }
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y]) pixels[(y + quiet) * side + x + quiet] = BLACK
            }
        }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(side, side, pixels)))
        val result = QRCodeReader().decode(bitmap, mapOf(DecodeHintType.PURE_BARCODE to true))
        assertEquals(payload, result.text)
    }

    private companion object {
        const val WHITE = -1
        const val BLACK = 0xFF000000.toInt()
    }
}
