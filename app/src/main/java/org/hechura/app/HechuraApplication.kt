package org.hechura.app

import android.app.Application
import io.sentry.android.core.SentryAndroid

class HechuraApplication : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.SENTRY_DSN.isNotBlank()) {
            SentryAndroid.init(this) { options ->
                options.dsn = BuildConfig.SENTRY_DSN
                options.isSendDefaultPii = false
                options.isEnableUserInteractionBreadcrumbs = false
            }
        }
        graph = AppGraph(this)
    }
}
