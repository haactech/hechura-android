package org.hechura.app.ui

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.media.MediaActionSound
import org.hechura.app.domain.CaptureCue
import org.hechura.app.domain.RingerMode
import org.hechura.app.domain.captureCues

/** Shutter click and a short vibration. The white flash is drawn by the camera screen. */
class ShutterCue(context: Context) {
    private val appContext = context.applicationContext
    private val sound = MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK) }

    fun play() {
        val cues = captureCues(ringerMode())
        if (CaptureCue.SHUTTER_SOUND in cues) {
            sound.play(MediaActionSound.SHUTTER_CLICK)
        }
        if (CaptureCue.VIBRATE in cues) vibrate()
    }

    fun release() {
        sound.release()
    }

    private fun ringerMode(): RingerMode {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return when (audio.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> RingerMode.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> RingerMode.VIBRATE
            else -> RingerMode.NORMAL
        }
    }

    private fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
                ?: (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!vibrator.hasVibrator()) return
        vibrator.vibrate(VibrationEffect.createOneShot(VIBRATION_MS, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    companion object {
        const val VIBRATION_MS = 40L
        const val FLASH_MS = 180
    }
}
