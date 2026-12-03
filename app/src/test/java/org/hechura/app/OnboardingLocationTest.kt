package org.hechura.app

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.hechura.app.domain.LOCATION_FIX_TIMEOUT_MS
import org.hechura.app.domain.LocationStart
import org.hechura.app.domain.clampOnboardingPage
import org.hechura.app.domain.firstOrTimeout
import org.hechura.app.domain.locationStart
import org.hechura.app.domain.onboardingStartPage
import org.hechura.app.domain.placeLabel
import org.hechura.app.json.HechuraJson
import org.hechura.app.model.ChatRequest
import org.hechura.app.model.DeviceLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingLocationTest {
    @Test
    fun firstRunAsksBeforeTheSystemDialog() {
        assertEquals(LocationStart.CONSENT, locationStart(canAsk = true, authorized = false))
    }

    @Test
    fun anExistingGrantTakesAFixBeforeTheFirstTurn() {
        assertEquals(LocationStart.FIX_THEN_CHAT, locationStart(canAsk = false, authorized = true))
    }

    @Test
    fun aDenialGoesStraightToChat() {
        assertEquals(LocationStart.CHAT_ONLY, locationStart(canAsk = false, authorized = false))
    }

    @Test
    fun aSlowFixDoesNotHoldTheFirstTurn() = runTest {
        val result = firstOrTimeout(LOCATION_FIX_TIMEOUT_MS) {
            delay(LOCATION_FIX_TIMEOUT_MS + 1_000)
            DeviceLocation(19.4, -99.1)
        }
        assertNull(result)
    }

    @Test
    fun aFastFixIsUsed() = runTest {
        val result = firstOrTimeout { DeviceLocation(19.4194, -99.1616) }
        assertEquals(19.4194, result!!.lat, 0.00001)
    }

    @Test
    fun placeLabelMatchesTheIosGeocoder() {
        assertEquals("Roma Norte, Ciudad de México", placeLabel("Roma Norte", "Ciudad de México"))
        assertEquals("Ciudad de México", placeLabel("  ", "Ciudad de México"))
        assertNull(placeLabel(null, " "))
    }

    @Test
    fun helpReopensThePlacementPage() {
        assertEquals(0, onboardingStartPage(fromHelp = false))
        assertEquals(1, onboardingStartPage(fromHelp = true))
        assertEquals(2, clampOnboardingPage(9))
        assertEquals(0, clampOnboardingPage(-1))
    }

    @Test
    fun theFirstTurnCarriesCoordinatesAndOmitsAnUnknownLabel() {
        val json = HechuraJson.parseToJsonElement(
            HechuraJson.encodeToString(
                ChatRequest.serializer(),
                ChatRequest(type = "image", imageUrl = "https://x/y.jpg", location = DeviceLocation(19.4194, -99.1616)),
            ),
        ).jsonObject
        assertEquals("https://x/y.jpg", json.getValue("image_url").jsonPrimitive.content)
        val location = json.getValue("location").jsonObject
        assertEquals(19.4194, location.getValue("lat").jsonPrimitive.content.toDouble(), 0.00001)
        assertFalse(location.containsKey("label"))
        assertTrue(json.getValue("type").jsonPrimitive.content == "image")
    }
}
