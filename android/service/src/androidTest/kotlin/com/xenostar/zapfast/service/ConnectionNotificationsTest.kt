package com.xenostar.zapfast.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xenostar.zapfast.core.data.ConnectionStatus
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The two channels and the notifications as posted (spec 006 AC-4, AC-9). Posting needs only the title, given here
 * directly; no core runs. The test APK has no launcher activity, so no tap action is set.
 */
@RunWith(AndroidJUnit4::class)
class ConnectionNotificationsTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notifications = ConnectionNotifications(context)

    @Before
    fun grantAndCreateChannels() {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        notifications.createChannels()
    }

    @After
    fun clear() {
        manager.cancelAll()
    }

    @Test
    fun theChannelsAreQuietAndLoud() {
        val connection = manager.getNotificationChannel(ConnectionNotifications.CHANNEL_CONNECTION)
        assertEquals(NotificationManagerCompat.IMPORTANCE_MIN, connection.importance)
        assertFalse(connection.canShowBadge())
        assertNull(connection.sound)
        assertEquals("Connection", connection.name)
        val errors = manager.getNotificationChannel(ConnectionNotifications.CHANNEL_ERRORS)
        assertEquals(NotificationManagerCompat.IMPORTANCE_DEFAULT, errors.importance)
        assertEquals("Errors", errors.name)
    }

    @Test
    fun eachTitleIsPostedOnTheConnectionChannel() {
        for (title in ConnectionStatus.entries) {
            notifications.showTitle(title)
            val expected = context.getString(title.text)
            // Android rate-limits an app's notification updates, so on a slow emulator an update lands late (CI,
            // change 006): wait for this title rather than reading once.
            val posted = awaitPosted(ConnectionNotifications.ID_CONNECTION) {
                it.extras.getString(Notification.EXTRA_TITLE) == expected
            }
            assertEquals(ConnectionNotifications.CHANNEL_CONNECTION, posted.channelId)
            assertEquals(expected, posted.extras.getString(Notification.EXTRA_TITLE))
            assertNull(posted.extras.getCharSequence(Notification.EXTRA_TEXT))
            assertNotNull(posted.smallIcon)
            assertNull(posted.contentIntent)
        }
    }

    @Test
    fun failureIsPostedOnErrorsAndCancelled() {
        notifications.showFailure()
        instrumentation.waitForIdleSync()
        val posted = posted(ConnectionNotifications.ID_FAILURE)
        assertEquals(ConnectionNotifications.CHANNEL_ERRORS, posted.channelId)
        assertEquals("ZapFast can't reach WhatsApp", posted.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Messages may be delayed. Tap to open.", posted.extras.getCharSequence(Notification.EXTRA_TEXT))
        notifications.clearFailure()
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(AWAIT_MS)
        while (manager.activeNotifications.any { it.id == ConnectionNotifications.ID_FAILURE } &&
            System.nanoTime() < deadline
        ) {
            Thread.sleep(POLL_MS)
        }
        assertNull(manager.activeNotifications.firstOrNull { it.id == ConnectionNotifications.ID_FAILURE })
    }

    private fun posted(id: Int): Notification = awaitPosted(id) { true }

    /** The active notification [id] once it matches [wanted], waiting up to [AWAIT_MS]; the last one seen otherwise. */
    private fun awaitPosted(id: Int, wanted: (Notification) -> Boolean): Notification {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(AWAIT_MS)
        var found: Notification? = null
        while (System.nanoTime() < deadline) {
            instrumentation.waitForIdleSync()
            found = manager.activeNotifications.firstOrNull { it.id == id }?.notification
            if (found != null && wanted(found)) return found
            Thread.sleep(POLL_MS)
        }
        assertNotNull("notification $id posted", found)
        return found!!
    }

    private companion object {
        const val AWAIT_MS = 3_000L
        const val POLL_MS = 100L
    }
}
