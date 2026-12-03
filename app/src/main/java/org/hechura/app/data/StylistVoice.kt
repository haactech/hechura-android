package org.hechura.app.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import org.hechura.app.domain.SPEECH_LANGUAGE
import org.hechura.app.domain.TtsPlan
import org.hechura.app.domain.ttsPlan

/**
 * The stylist's voice. Audio comes from `POST /tts`; the device voice (es-MX)
 * speaks when that call fails or the backend has no voice. Playback takes
 * audio focus and gives it back when it ends.
 */
class StylistVoice(
    context: Context,
    private val fetch: suspend (String) -> Pair<Int?, ByteArray>,
) {
    private val appContext = context.applicationContext
    private val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(speechAttributes())
        .build()
    private var stopped = false
    private var player: MediaPlayer? = null
    private var deviceVoice: TextToSpeech? = null
    private var waiting: kotlin.coroutines.Continuation<Unit>? = null

    suspend fun speak(text: String) {
        stop()
        if (text.isBlank()) return
        stopped = false
        requestFocus()
        val (status, bytes) = fetch(text)
        if (stopped) {
            abandonFocus()
            return
        }
        when (ttsPlan(stopped, status, bytes.size)) {
            TtsPlan.DISCARD -> abandonFocus()
            TtsPlan.PLAY -> playMpeg(bytes)
            TtsPlan.FALLBACK -> speakOnDevice(text)
        }
    }

    fun stop() {
        stopped = true
        player?.setOnCompletionListener(null)
        player?.setOnErrorListener(null)
        runCatching { player?.stop() }
        player?.release()
        player = null
        deviceVoice?.setOnUtteranceProgressListener(null)
        deviceVoice?.stop()
        end()
    }

    private suspend fun playMpeg(bytes: ByteArray) {
        val file = File.createTempFile("hechura-tts", ".mp3", appContext.cacheDir)
        file.writeBytes(bytes)
        suspendCancellableCoroutine { cont ->
            waiting = cont
            cont.invokeOnCancellation { stop() }
            val media = MediaPlayer()
            player = media
            media.setAudioAttributes(speechAttributes())
            media.setOnCompletionListener { finishPlayback(file) }
            media.setOnErrorListener { _, _, _ ->
                finishPlayback(file)
                true
            }
            runCatching {
                media.setDataSource(file.absolutePath)
                media.prepare()
                media.start()
            }.onFailure { finishPlayback(file) }
        }
    }

    private fun finishPlayback(file: File) {
        player?.release()
        player = null
        file.delete()
        end()
    }

    private fun end() {
        val cont = waiting
        waiting = null
        cont?.resume(Unit)
        abandonFocus()
    }

    private suspend fun speakOnDevice(text: String) {
        val engine: TextToSpeech? = deviceVoice ?: suspendCancellableCoroutine { created ->
            val holder = arrayOfNulls<TextToSpeech>(1)
            holder[0] = TextToSpeech(appContext) { status ->
                if (created.isActive) {
                    created.resume(if (status == TextToSpeech.SUCCESS) holder[0] else null)
                }
            }
        }
        deviceVoice = engine
        if (engine == null || stopped) {
            abandonFocus()
            return
        }
        engine.language = Locale.forLanguageTag(SPEECH_LANGUAGE)
        suspendCancellableCoroutine { cont ->
            waiting = cont
            cont.invokeOnCancellation { stop() }
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) {
                    end()
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    end()
                }
            })
            val spoken = engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "hechura-tts")
            if (spoken == TextToSpeech.ERROR) end()
        }
    }

    private fun requestFocus() {
        audio.requestAudioFocus(focusRequest)
    }

    private fun abandonFocus() {
        audio.abandonAudioFocusRequest(focusRequest)
    }

    private fun speechAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
}
