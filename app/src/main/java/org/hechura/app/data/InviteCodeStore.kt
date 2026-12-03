package org.hechura.app.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.hechura.app.domain.InviteCode

/**
 * The tester code lives in EncryptedSharedPreferences (Keystore-backed).
 * It is the only identity the closed test uses: no name, email or account.
 */
class InviteCodeStore(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        FILE,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun current(): String? = prefs.getString(KEY, null)?.takeIf { InviteCode.isComplete(it) }

    fun save(raw: String) {
        prefs.edit().putString(KEY, InviteCode.formatted(raw)).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private companion object {
        const val FILE = "org.hechura.app.invite"
        const val KEY = "invite-code"
    }
}
