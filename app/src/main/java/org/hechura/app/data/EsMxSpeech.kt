package org.hechura.app.data

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import org.hechura.app.domain.SPEECH_LANGUAGE

/**
 * Hold-to-talk recognizer fixed to es-MX. Recording takes audio focus and
 * releases it when the finger lifts.
 */
class EsMxSpeech(context: Context) {
    private val appContext = context.applicationContext
    private val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .build()
    private var recognizer: SpeechRecognizer? = null
    private var onPartial: (String) -> Unit = {}
    private var onFinal: (String) -> Unit = {}

    fun available(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun start(onPartial: (String) -> Unit, onFinal: (String) -> Unit) {
        this.onPartial = onPartial
        this.onFinal = onFinal
        audio.requestAudioFocus(focus)
        val engine = recognizer ?: SpeechRecognizer.createSpeechRecognizer(appContext).also { created ->
            created.setRecognitionListener(listener)
            recognizer = created
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, SPEECH_LANGUAGE)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, SPEECH_LANGUAGE)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        engine.startListening(intent)
    }

    fun stop() {
        recognizer?.stopListening()
        audio.abandonAudioFocusRequest(focus)
    }

    fun destroy() {
        recognizer?.destroy()
        recognizer = null
        audio.abandonAudioFocusRequest(focus)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
        override fun onPartialResults(partialResults: Bundle?) {
            firstText(partialResults)?.let(onPartial)
        }
        override fun onResults(results: Bundle?) {
            onFinal(firstText(results).orEmpty())
        }
        override fun onError(error: Int) {
            onFinal("")
        }
    }

    private fun firstText(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
}
