package org.hechura.app.crash

/**
 * Hook for a crash reporter. Sentry is intentionally not wired in the MVP:
 * do not commit a DSN. When it is added, read the DSN from BuildConfig or CI
 * and replace [NoOpCrashReporter] in [org.hechura.app.AppGraph].
 */
interface CrashReporter {
    fun capture(error: Throwable, extras: Map<String, String> = emptyMap())
}

object NoOpCrashReporter : CrashReporter {
    override fun capture(error: Throwable, extras: Map<String, String>) = Unit
}
