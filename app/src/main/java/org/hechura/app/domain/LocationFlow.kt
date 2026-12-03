package org.hechura.app.domain

import kotlinx.coroutines.withTimeoutOrNull
import org.hechura.app.model.DeviceLocation

/** What happens before the first stylist turn, matching LocationService on iOS. */
enum class LocationStart {
    /** The system has never been asked: explain it, then the permission alert. */
    CONSENT,

    /** Permission already granted: take one fix, then open the session. */
    FIX_THEN_CHAT,

    /** Denied or unavailable: the server asks for the area in the conversation. */
    CHAT_ONLY,
}

fun locationStart(canAsk: Boolean, authorized: Boolean): LocationStart = when {
    canAsk -> LocationStart.CONSENT
    authorized -> LocationStart.FIX_THEN_CHAT
    else -> LocationStart.CHAT_ONLY
}

/** A fix that takes longer than this is not worth delaying the first turn for. */
const val LOCATION_FIX_TIMEOUT_MS = 6_000L

suspend fun <T> firstOrTimeout(timeoutMs: Long = LOCATION_FIX_TIMEOUT_MS, block: suspend () -> T): T? =
    withTimeoutOrNull(timeoutMs) { block() }

/** "Roma Norte, Ciudad de México" when the geocoder knows the place. */
fun placeLabel(subLocality: String?, locality: String?): String? {
    val parts = listOfNotNull(subLocality, locality).map { it.trim() }.filter { it.isNotEmpty() }
    return parts.joinToString(", ").ifEmpty { null }
}

const val ONBOARDING_PAGE_COUNT = 3

/** Help reopens the placement page. A first run starts at the beginning. */
fun onboardingStartPage(fromHelp: Boolean): Int = if (fromHelp) 1 else 0

fun clampOnboardingPage(page: Int): Int = page.coerceIn(0, ONBOARDING_PAGE_COUNT - 1)
