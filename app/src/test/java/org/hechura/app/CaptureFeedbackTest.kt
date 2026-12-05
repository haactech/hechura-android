package org.hechura.app

import org.hechura.app.domain.CaptureCue
import org.hechura.app.domain.RingerMode
import org.hechura.app.domain.captureCues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureFeedbackTest {
    @Test
    fun aNormalRingerClicksVibratesAndFlashes() {
        assertEquals(
            setOf(CaptureCue.SHUTTER_SOUND, CaptureCue.VIBRATE, CaptureCue.FLASH),
            captureCues(RingerMode.NORMAL),
        )
    }

    @Test
    fun silentAndVibrateStillShowThePhotoWasTaken() {
        for (ringer in listOf(RingerMode.SILENT, RingerMode.VIBRATE)) {
            val cues = captureCues(ringer)
            assertTrue(CaptureCue.VIBRATE in cues)
            assertTrue(CaptureCue.FLASH in cues)
            assertFalse(CaptureCue.SHUTTER_SOUND in cues)
        }
    }
}
