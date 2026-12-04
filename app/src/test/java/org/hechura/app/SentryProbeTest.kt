package org.hechura.app

import org.hechura.app.crash.sentryProbeReady
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SentryProbeTest {
    @Test
    fun aBlankDsnOrAStoppedSdkDoesNotSend() {
        assertFalse(sentryProbeReady("", sdkEnabled = true))
        assertFalse(sentryProbeReady("   ", sdkEnabled = true))
        assertFalse(sentryProbeReady("https://example.ingest.sentry.io/1", sdkEnabled = false))
    }

    @Test
    fun aDsnAndAnEnabledSdkCanSend() {
        assertTrue(sentryProbeReady("https://example.ingest.sentry.io/1", sdkEnabled = true))
    }
}
