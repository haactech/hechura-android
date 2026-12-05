package org.hechura.app

import org.hechura.app.data.RecentRecommendation
import org.hechura.app.json.StorageJson
import org.hechura.app.model.ChatResponse
import org.hechura.app.model.InputMode
import org.hechura.app.model.StyleBriefDto
import org.hechura.app.model.StyleDirectionDto
import org.hechura.app.model.StyleIdeaDto
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentRecommendationTest {
    @Test fun resumingAfterProcessDeathKeepsEditableIdeas() {
        val direction = StyleDirectionDto(
            brief = StyleBriefDto("Resumen", colorSeason = "Invierno"),
            ideas = listOf(StyleIdeaDto("azul", "upper_body", "Camisa", priceMaxMxn = 900.0, garmentType = "oxford")),
        )
        val session = RecentRecommendation(
            "sesion", "imagen",
            ChatResponse("sesion", "done", 4, "Resultado", InputMode.NONE, isFinal = true, looksGenerating = true),
            direction, setOf("azul"), "Más casual",
        )
        val stored = StorageJson.encodeToString(RecentRecommendation.serializer(), session)
        assertEquals(session, StorageJson.decodeFromString<RecentRecommendation>(stored))
    }
}
