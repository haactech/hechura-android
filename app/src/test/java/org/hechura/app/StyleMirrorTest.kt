package org.hechura.app

import org.hechura.app.domain.comparisonFraction
import org.hechura.app.domain.mirrorPages
import org.hechura.app.domain.snapTape
import org.hechura.app.domain.tapeFraction
import org.hechura.app.model.LookItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleMirrorTest {
    @Test
    fun tapeFractionAndSnap() {
        assertEquals(0.5f, tapeFraction(1500.0, 500.0, 2500.0), 0.001f)
        assertEquals(0f, tapeFraction(10.0, 10.0, 10.0), 0.001f)
        assertEquals(2600.0, snapTape(2570.0, 500.0, 10000.0, 100.0), 0.001)
        assertEquals(500.0, snapTape(1.0, 500.0, 1000.0, 100.0), 0.001)
    }

    @Test
    fun comparisonHandleStaysOffTheEdge() {
        assertEquals(0.02f, comparisonFraction(-20f, 100f), 0.001f)
        assertEquals(0.98f, comparisonFraction(200f, 100f), 0.001f)
        assertEquals(0.5f, comparisonFraction(10f, 0f), 0.001f)
    }

    @Test
    fun mirrorStartsWithTheOriginalPhoto() {
        val look = LookItem("look_1", "Lino", "d", "v", "ready", "https://x/1.jpg", null, emptyList())
        val pages = mirrorPages("https://x/me.jpg", listOf(look))
        assertEquals(listOf("original", "look_1"), pages.map { it.id })
        assertTrue(pages.first().isOriginal)
        assertEquals("Lino", pages[1].name)
    }
}
