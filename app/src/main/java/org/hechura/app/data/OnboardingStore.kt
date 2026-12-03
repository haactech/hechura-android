package org.hechura.app.data

import android.content.Context

/** Shown once before the camera, and again from the camera's help button. */
class OnboardingStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun hasSeen(): Boolean = prefs.getBoolean(KEY, false)

    fun markSeen() {
        prefs.edit().putBoolean(KEY, true).apply()
    }

    companion object {
        const val KEY = "hasSeenCameraOnboarding"
        private const val FILE = "org.hechura.app.onboarding"
    }
}
