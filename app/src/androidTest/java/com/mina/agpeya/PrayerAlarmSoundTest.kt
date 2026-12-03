package com.mina.agpeya

import android.media.MediaPlayer
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mina.agpeya.alarm.alarmSoundUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrayerAlarmSoundTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun bundledDefaultCanBePreparedForPlayback() {
        val uri = alarmSoundUri(context, null)
        assertEquals("android.resource", uri.scheme)
        val player = MediaPlayer()
        try {
            player.setDataSource(context, uri)
            player.prepare()
            assertTrue(player.duration > 0)
        } finally {
            player.release()
        }
    }

    @Test
    fun customRingtoneIsPreserved() {
        val custom = "content://media/internal/audio/media/123"
        assertEquals(Uri.parse(custom), alarmSoundUri(context, custom))
    }
}
