package org.hechura.app.data

import android.content.Context

/**
 * Express consent for the full-body photo. A notice that changes what the
 * photo is used for gets a new [NOTICE_VERSION] and the app asks again.
 */
class PhotoConsentStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isGiven(): Boolean = prefs.getString(KEY, null) == NOTICE_VERSION

    fun give() {
        if (isGiven()) return
        prefs.edit().putString(KEY, NOTICE_VERSION).apply()
    }

    companion object {
        const val NOTICE_VERSION = "2026-12-02"
        const val NOTICE_URL = "https://hechura.org/privacidad/"
        private const val FILE = "org.hechura.app.consent"
        private const val KEY = "photoConsentVersion"
    }
}
