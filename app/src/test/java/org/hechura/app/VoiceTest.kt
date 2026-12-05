package org.hechura.app

import org.hechura.app.domain.SPEECH_LANGUAGE
import org.hechura.app.domain.TtsPlan
import org.hechura.app.domain.VoiceCapture
import org.hechura.app.domain.spokenLine
import org.hechura.app.domain.ttsPlan
import org.hechura.app.json.HechuraJson
import org.hechura.app.model.TtsRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceTest {
    @Test
    fun speechIsMexicanSpanish() {
        assertEquals("es-MX", SPEECH_LANGUAGE)
    }

    @Test
    fun ttsBodyIsTheTextField() {
        val json = HechuraJson.encodeToString(TtsRequest.serializer(), TtsRequest("Hola, ¿qué tal?"))
        assertEquals("""{"text":"Hola, ¿qué tal?"}""", json)
    }

    @Test
    fun ttsFallsBackUnlessTheBackendReturnsAudio() {
        assertEquals(TtsPlan.PLAY, ttsPlan(stopped = false, httpStatus = 200, byteCount = 12))
        assertEquals(TtsPlan.FALLBACK, ttsPlan(stopped = false, httpStatus = 503, byteCount = 4))
        assertEquals(TtsPlan.FALLBACK, ttsPlan(stopped = false, httpStatus = 200, byteCount = 0))
        assertEquals(TtsPlan.FALLBACK, ttsPlan(stopped = false, httpStatus = null, byteCount = 0))
        assertEquals(TtsPlan.DISCARD, ttsPlan(stopped = true, httpStatus = 200, byteCount = 20))
    }

    @Test
    fun speechFieldIsWhatGetsHeard() {
        assertEquals("en voz alta", spokenLine("  en voz alta ", "en pantalla"))
        assertEquals("en pantalla", spokenLine("  ", "en pantalla"))
        assertEquals("en pantalla", spokenLine(null, "en pantalla"))
    }

    @Test
    fun holdToTalkConfirmsBeforeSending() {
        var voice = VoiceCapture()
        voice = voice.press()
        assertTrue(voice.listening)
        voice = voice.partial("quiero")
        voice = voice.release()
        assertFalse(voice.listening)
        assertFalse(voice.canSend())
        voice = voice.finalText("quiero lino")
        assertEquals("quiero lino", voice.pending)
        assertTrue(voice.canSend())
        voice = voice.retry()
        assertNull(voice.pending)
        assertFalse(voice.canSend())
    }

    @Test
    fun anEmptyFinalDoesNotSend() {
        val voice = VoiceCapture().press().release().finalText("   ")
        assertNull(voice.pending)
        assertFalse(voice.canSend())
    }

    @Test
    fun grantingMicInSettingsClearsDenialWithoutStartingRecording() {
        val granted = VoiceCapture().deniedMic().permissionGranted()
        assertFalse(granted.denied)
        assertFalse(granted.listening)
        assertTrue(granted.press().listening)
    }

    @Test
    fun aDeniedMicDoesNotListen() {
        val voice = VoiceCapture().press().deniedMic()
        assertTrue(voice.denied)
        assertFalse(voice.listening)
        assertFalse(voice.canSend())
    }
}
