package org.hechura.app

import org.hechura.app.domain.garmentOptions
import org.hechura.app.domain.hasOtherOptions
import org.hechura.app.model.ProductDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GarmentOptionsTest {
    @Test
    fun theFirstListingIsThePickAndTheRestAreAlternatives() {
        val options = garmentOptions(
            listOf(
                product("a", "Camisa de lino"),
                product("b", "Camisa oxford"),
                product("c", "Camisa de popelina"),
            ),
        )
        assertEquals("a", options.chosen!!.id)
        assertEquals(listOf("b", "c"), options.others.map { it.id })
        assertTrue(hasOtherOptions(options.chosen.let { listOf(it) + options.others }))
    }

    @Test
    fun aSingleListingHasNothingElseToShow() {
        val only = listOf(product("a", "Polo"))
        assertTrue(garmentOptions(only).others.isEmpty())
        assertFalse(hasOtherOptions(only))
        assertFalse(hasOtherOptions(emptyList()))
    }

    @Test
    fun theSameListingIsNotShownTwice() {
        val repeated = product("a", "Saco")
        val options = garmentOptions(listOf(repeated, repeated, product("b", "Blazer")))
        assertEquals("a", options.chosen!!.id)
        assertEquals(listOf("b"), options.others.map { it.id })
    }

    private fun product(id: String, title: String) = ProductDto(
        id = id,
        title = title,
        store = "Liverpool",
        price = 100.0,
        currency = "MXN",
    )
}
