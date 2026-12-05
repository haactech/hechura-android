package org.hechura.app.domain

/** What the person gets the moment the shutter fires. */
enum class CaptureCue {
    SHUTTER_SOUND,
    VIBRATE,
    FLASH,
}

enum class RingerMode {
    NORMAL,
    VIBRATE,
    SILENT,
}

/**
 * Sound follows the ringer. Vibration and the screen flash always run, so a
 * phone on silent still shows that the photo was taken.
 */
fun captureCues(ringer: RingerMode): Set<CaptureCue> = when (ringer) {
    RingerMode.NORMAL -> setOf(CaptureCue.SHUTTER_SOUND, CaptureCue.VIBRATE, CaptureCue.FLASH)
    RingerMode.VIBRATE, RingerMode.SILENT -> setOf(CaptureCue.VIBRATE, CaptureCue.FLASH)
}
