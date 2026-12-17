package com.bartku.portsidemobile

import android.app.NotificationManager
import com.bartku.portsidemobile.terminal.TerminalSessionService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TerminalSessionServiceTest {
    @Test
    fun createsLowImportanceSessionChannel() {
        val controller = Robolectric.buildService(TerminalSessionService::class.java).create()
        val service = controller.get()
        val manager = service.getSystemService(NotificationManager::class.java)

        val channel = manager.getNotificationChannel("active_ssh_sessions")

        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
        assertEquals(false, channel.shouldVibrate())
        controller.destroy()
    }
}
