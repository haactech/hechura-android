package org.hechura.app

import org.hechura.app.domain.CaptureLens
import org.hechura.app.domain.availableLens
import org.hechura.app.domain.mlKitToVision
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureLensTest {
    @Test
    fun anUnknownValueStaysOnTheBackCamera() {
        assertEquals(CaptureLens.BACK, CaptureLens.fromStored(null))
        assertEquals(CaptureLens.BACK, CaptureLens.fromStored(""))
        assertEquals(CaptureLens.BACK, CaptureLens.fromStored("selfie"))
        assertEquals(CaptureLens.FRONT, CaptureLens.fromStored("front"))
    }

    @Test
    fun togglingRemembersARoundTrip() {
        assertEquals(CaptureLens.FRONT, CaptureLens.BACK.toggled())
        assertEquals(CaptureLens.BACK, CaptureLens.FRONT.toggled())
        assertEquals("front", CaptureLens.FRONT.stored())
        assertEquals("back", CaptureLens.BACK.stored())
        assertEquals(CaptureLens.FRONT, CaptureLens.FRONT.toggled().toggled())
    }

    @Test
    fun aMissingCameraFallsBackToTheOneThatExists() {
        assertEquals(CaptureLens.BACK, availableLens(CaptureLens.FRONT, hasFront = false, hasBack = true))
        assertEquals(CaptureLens.FRONT, availableLens(CaptureLens.BACK, hasFront = true, hasBack = false))
        assertEquals(CaptureLens.FRONT, availableLens(CaptureLens.FRONT, hasFront = true, hasBack = true))
        assertEquals(CaptureLens.BACK, availableLens(CaptureLens.BACK, hasFront = true, hasBack = true))
    }

    @Test
    fun theFrontCameraMirrorsGuideCoordinates() {
        val width = 200f
        val height = 400f
        val left = mlKitToVision(x = 0f, y = 100f, confidence = 1f, width = width, height = height, mirrorX = true)
        val right = mlKitToVision(x = 0f, y = 100f, confidence = 1f, width = width, height = height, mirrorX = false)
        assertEquals(1f, left.x, 0.001f)
        assertEquals(0f, right.x, 0.001f)
        assertEquals(left.y, right.y, 0.001f)
    }
}
