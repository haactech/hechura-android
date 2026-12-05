package org.hechura.app.domain

/** Device speech and the stylist's voice both use Mexican Spanish. */
const val SPEECH_LANGUAGE = "es-MX"

/** After the finger lifts, wait this long for the recognizer's final text. */
const val STT_FINAL_TIMEOUT_MS = 3_000L

const val SESSION_ID_HEADER = "X-Session-ID"

/** What `POST /tts` should do. A stop that lands before playback discards the audio. */
enum class TtsPlan { PLAY, FALLBACK, DISCARD }

fun ttsPlan(stopped: Boolean, httpStatus: Int?, byteCount: Int): TtsPlan = when {
    stopped -> TtsPlan.DISCARD
    httpStatus == 200 && byteCount > 0 -> TtsPlan.PLAY
    else -> TtsPlan.FALLBACK
}

/** `speech` is written to be heard; `message` is the fallback. */
fun spokenLine(speech: String?, message: String): String {
    val spoken = speech?.trim().orEmpty()
    return if (spoken.isEmpty()) message else spoken
}

data class VoiceCapture(
    val listening: Boolean = false,
    val transcript: String = "",
    val pending: String? = null,
    val finalized: Boolean = false,
    val denied: Boolean = false,
) {
    fun press(): VoiceCapture = copy(
        listening = true,
        transcript = "",
        pending = null,
        finalized = false,
        denied = false,
    )

    fun permissionGranted(): VoiceCapture = copy(denied = false)

    fun deniedMic(): VoiceCapture = copy(listening = false, denied = true, pending = null)

    fun partial(text: String): VoiceCapture = if (listening || !finalized) copy(transcript = text) else this

    fun release(): VoiceCapture = copy(listening = false)

    fun finalText(text: String): VoiceCapture {
        val clean = text.trim().ifEmpty { transcript.trim() }
        return copy(
            listening = false,
            transcript = clean,
            pending = clean.ifEmpty { null },
            finalized = true,
        )
    }

    fun retry(): VoiceCapture = copy(pending = null, transcript = "", finalized = false, listening = false)

    fun canSend(): Boolean = !pending.isNullOrBlank()
}
