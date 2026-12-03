package org.hechura.app

import org.hechura.app.crash.CrashReporter
import org.hechura.app.crash.NoOpCrashReporter
import org.hechura.app.crash.crashReporterFor
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashReporterTest {
    @Test
    fun aBlankDsnStaysANoOpAndDoesNotBuildSentry() {
        var built = false
        val reporter = crashReporterFor("") {
            built = true
            error("sentry should not be constructed")
        }
        assertSame(NoOpCrashReporter, reporter)
        assertTrue(!built)
    }

    @Test
    fun aDsnUsesTheEnabledReporter() {
        val enabled = object : CrashReporter {
            override fun capture(error: Throwable, extras: Map<String, String>) = Unit
        }
        assertSame(enabled, crashReporterFor("https://example.ingest.sentry.io/1") { enabled })
    }
}
