package org.hechura.app.data

import android.content.Context
import org.hechura.app.domain.CaptureLens

/** Last camera the person used. Survives leaving the screen and restarting the app. */
class CameraLensStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun current(): CaptureLens = CaptureLens.fromStored(prefs.getString(KEY, null))

    fun save(lens: CaptureLens) {
        prefs.edit().putString(KEY, lens.stored()).apply()
    }

    companion object {
        const val FILE = "org.hechura.app.camera"
        const val KEY = "captureLens"
    }
}
