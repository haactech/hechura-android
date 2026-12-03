package org.hechura.app.crash

import io.sentry.Sentry

class SentryCrashReporter : CrashReporter {
    override fun capture(error: Throwable, extras: Map<String, String>) {
        Sentry.captureException(error) { scope ->
            extras.forEach { (key, value) -> scope.setExtra(key, value) }
        }
    }
}
