package org.hechura.app

import android.content.Context
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.hechura.app.crash.NoOpCrashReporter
import org.hechura.app.data.HechuraClient
import org.hechura.app.data.InviteCodeStore
import org.hechura.app.data.PhotoConsentStore
import org.hechura.app.data.SavedLooksStore

class AppGraph(context: Context) {
    val crashReporter = NoOpCrashReporter
    val inviteStore = InviteCodeStore(context)
    val consentStore = PhotoConsentStore(context)
    val savedLooks = SavedLooksStore(context.filesDir)

    private val unauthorized = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val unauthorizedEvents = unauthorized.asSharedFlow()

    val client = HechuraClient(
        baseUrl = BuildConfig.API_BASE_URL,
        inviteCode = { inviteStore.current() },
        onUnauthorized = {
            inviteStore.clear()
            unauthorized.tryEmit(Unit)
        },
        crashReporter = crashReporter,
    )
}
