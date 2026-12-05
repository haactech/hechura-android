package org.hechura.app

import org.hechura.app.domain.TiltGate
import org.hechura.app.domain.pitchFromVerticalDegrees
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneTiltTest {
    @Test
    fun anUprightPhoneLooksStraightAhead() {
        val pitch = pitchFromVerticalDegrees(x = 0f, y = 9.8f, z = 0f)
        assertEquals(0f, pitch!!, 0.5f)
    }

    @Test
    fun lookingUpOrDownIsThePitchAwayFromVertical() {
        val fromBelow = pitchFromVerticalDegrees(x = 0f, y = 8.49f, z = 4.9f)
        val fromAbove = pitchFromVerticalDegrees(x = 0f, y = 8.49f, z = -4.9f)
        assertEquals(30f, fromBelow!!, 1f)
        assertEquals(-30f, fromAbove!!, 1f)
        assertEquals(90f, pitchFromVerticalDegrees(0f, 0f, 9.8f)!!, 0.5f)
    }

    @Test
    fun aTinyReadingIsNotGravity() {
        assertNull(pitchFromVerticalDegrees(0.1f, 0.1f, 0.1f))
    }

    @Test
    fun theGateBlocksPast25AndClearsUnder18() {
        val gate = TiltGate()
        assertFalse(gate.onPitch(20f))
        assertTrue(gate.onPitch(26f))
        assertTrue(gate.onPitch(-20f))
        assertFalse(gate.onPitch(10f))
        assertFalse(gate.onPitch(-24f))
        assertTrue(gate.onPitch(25.1f))
    }
}
