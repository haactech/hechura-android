package org.hechura.app.crash

/** A test event can leave the device only when a DSN was baked in and the SDK started. */
fun sentryProbeReady(dsn: String, sdkEnabled: Boolean): Boolean =
    dsn.isNotBlank() && sdkEnabled
