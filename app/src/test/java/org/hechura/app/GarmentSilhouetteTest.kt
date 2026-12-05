package org.hechura.app

import org.hechura.app.domain.GarmentSilhouette
import org.hechura.app.domain.garmentSilhouette
import org.junit.Assert.assertEquals
import org.junit.Test

class GarmentSilhouetteTest {
    @Test
    fun theServerTypeWinsOverTheName() {
        assertEquals(
            GarmentSilhouette.CARGO,
            garmentSilhouette("cargo", "Pantalón recto"),
        )
    }

    @Test
    fun eachCutInTheTicketMapsToItsOwnDrawing() {
        val cases = listOf(
            "Pantalón recto" to GarmentSilhouette.STRAIGHT_PANTS,
            "Pantalón chino" to GarmentSilhouette.CHINO,
            "Pantalón de vestir" to GarmentSilhouette.DRESS_PANTS,
            "Cargo" to GarmentSilhouette.CARGO,
            "Jeans" to GarmentSilhouette.JEANS,
            "Chamarra bomber" to GarmentSilhouette.BOMBER,
            "Trucker" to GarmentSilhouette.TRUCKER,
            "Saco" to GarmentSilhouette.BLAZER,
            "Sobrecamisa" to GarmentSilhouette.OVERSHIRT,
            "Polo de punto" to GarmentSilhouette.POLO,
            "Camisa oxford" to GarmentSilhouette.OXFORD,
            "Playera" to GarmentSilhouette.TEE,
        )
        cases.forEach { (label, expected) ->
            assertEquals(label, expected, garmentSilhouette(null, label))
        }
    }

    @Test
    fun accentsAndTheFixedFieldUseTheSameWords() {
        assertEquals(GarmentSilhouette.CHINO, garmentSilhouette("Chino", ""))
        assertEquals(GarmentSilhouette.OVERSHIRT, garmentSilhouette("sobrecamisa", "camisa"))
        assertEquals(GarmentSilhouette.JEANS, garmentSilhouette(null, "Mezclilla"))
        assertEquals(GarmentSilhouette.OXFORD, garmentSilhouette(null, "Camisa de lino"))
    }

    @Test
    fun anUnknownGarmentStillGetsADrawing() {
        assertEquals(GarmentSilhouette.GENERIC, garmentSilhouette(null, "Cinturón de cuero"))
        assertEquals(GarmentSilhouette.GENERIC, garmentSilhouette(null, ""))
    }
}
