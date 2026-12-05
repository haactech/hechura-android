package org.hechura.app

import android.content.Context
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.hechura.app.crash.SentryCrashReporter
import org.hechura.app.crash.crashReporterFor
import org.hechura.app.data.AnalyticsQueue
import org.hechura.app.data.AnalyticsTracker
import org.hechura.app.data.HechuraClient
import org.hechura.app.data.InstallIdStore
import org.hechura.app.data.TrackOnce
import org.hechura.app.data.InviteCodeStore
import org.hechura.app.data.LastPhotoStore
import org.hechura.app.data.PhotoConsentStore
import org.hechura.app.data.SavedLooksStore
import org.hechura.app.domain.AnalyticsContext
import org.hechura.app.domain.AnalyticsSessionType
import org.hechura.app.domain.LAST_PHOTO_RETENTION_MS

class AppGraph(context: Context) {
    val crashReporter = crashReporterFor(BuildConfig.SENTRY_DSN) { SentryCrashReporter() }
    val inviteStore = InviteCodeStore(context)
    val consentStore = PhotoConsentStore(context)
    val savedLooks = SavedLooksStore(context.filesDir)
    val recent = org.hechura.app.data.RecentRecommendationStore(context)
    val lastPhoto = LastPhotoStore(context.filesDir, LAST_PHOTO_RETENTION_MS)

    private val unauthorized = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val unauthorizedEvents = unauthorized.asSharedFlow()

    val client = HechuraClient(
        baseUrl = BuildConfig.API_BASE_URL,
        inviteCode = { inviteStore.current() },
        onUnauthorized = {
            inviteStore.clear()
            recent.clear()
            unauthorized.tryEmit(Unit)
        },
        crashReporter = crashReporter,
    )

    private val installId = InstallIdStore(File(context.filesDir, "install_id.txt"))
    val analytics = AnalyticsTracker(
        queue = AnalyticsQueue(File(context.filesDir, "analytics_queue.json")),
        once = TrackOnce(File(context.filesDir, "analytics_once.txt")),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        context = {
            AnalyticsContext(
                installId = installId.get(),
                appVersion = BuildConfig.VERSION_NAME,
                appBuild = BuildConfig.VERSION_CODE.toString(),
                sessionType = if (BuildConfig.DEBUG) AnalyticsSessionType.INTERNAL else AnalyticsSessionType.PARTICIPANT,
            )
        },
        post = { events -> client.postEvents(events) },
    )
}
