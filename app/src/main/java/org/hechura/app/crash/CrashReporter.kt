package org.hechura.app.crash

/**
 * Crash reporting. A blank DSN keeps the no-op. The DSN comes from BuildConfig
 * and is never stored in the repo.
 */
interface CrashReporter {
    fun capture(error: Throwable, extras: Map<String, String> = emptyMap())
}

object NoOpCrashReporter : CrashReporter {
    override fun capture(error: Throwable, extras: Map<String, String>) = Unit
}

/** Picks the reporter without loading Sentry when the DSN is blank. */
fun crashReporterFor(dsn: String, enabled: () -> CrashReporter): CrashReporter =
    if (dsn.isBlank()) NoOpCrashReporter else enabled()
