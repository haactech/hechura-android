package org.hechura.app

import org.hechura.app.domain.SelectionMemory
import org.hechura.app.domain.canReviseSelection
import org.hechura.app.domain.isStalePreviewSelection
import org.hechura.app.domain.rememberSelection
import org.hechura.app.model.StyleDirectionDto
import org.hechura.app.model.StyleIdeaDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionMemoryTest {
    private val nine = direction(
        ideas("idea_1", "idea_2", "idea_3", "idea_4", "idea_5", "idea_6", "idea_7", "idea_8", "idea_9"),
    )

    @Test
    fun recommendationKeepsTheIdeasTheMarksAndTheComment() {
        val marked = SelectionMemory(
            direction = nine,
            selectedIdeaIds = setOf("idea_1", "idea_4"),
            comment = "más casual",
        )
        val kept = rememberSelection(marked, preview = false, incoming = null)
        assertEquals(nine, kept.direction)
        assertEquals(setOf("idea_1", "idea_4"), kept.selectedIdeaIds)
        assertEquals("más casual", kept.comment)
        assertTrue(canReviseSelection(recommendationReady = true, direction = kept.direction))
    }

    @Test
    fun reviseStaysHiddenUntilThereIsARecommendationAndIdeas() {
        assertFalse(canReviseSelection(recommendationReady = false, direction = nine))
        assertFalse(canReviseSelection(recommendationReady = true, direction = null))
        assertFalse(canReviseSelection(recommendationReady = true, direction = direction(emptyList())))
    }

    @Test
    fun aDifferentProposalStartsUnmarked() {
        val marked = SelectionMemory(nine, setOf("idea_1"), "sin negro")
        val fresh = rememberSelection(marked, preview = true, incoming = direction(ideas("idea_a", "idea_b")))
        assertEquals(listOf("idea_a", "idea_b"), fresh.direction!!.ideas.map { it.id })
        assertTrue(fresh.selectedIdeaIds.isEmpty())
        assertEquals("", fresh.comment)
    }

    @Test
    fun theSameIdeasKeepLocalMarksUnlessTheServerEchoesThem() {
        val marked = SelectionMemory(nine, setOf("idea_2", "idea_5"), "más claro")
        val kept = rememberSelection(marked, preview = true, incoming = nine)
        assertEquals(setOf("idea_2", "idea_5"), kept.selectedIdeaIds)
        assertEquals("más claro", kept.comment)

        val echoed = nine.copy(selected = listOf("idea_9"), feedback = "solo el saco")
        val fromServer = rememberSelection(marked, preview = true, incoming = echoed)
        assertEquals(setOf("idea_9"), fromServer.selectedIdeaIds)
        assertEquals("solo el saco", fromServer.comment)
    }

    @Test
    fun stalePreviewConflictIsTheKnown409() {
        assertTrue(isStalePreviewSelection(409, """{"error":"no style preview is waiting for a selection"}"""))
        assertFalse(isStalePreviewSelection(409, "session already initialized"))
        assertFalse(isStalePreviewSelection(400, "no style preview is waiting for a selection"))
    }

    private fun ideas(vararg ids: String) = ids.map { StyleIdeaDto(id = it, slot = "upper_body", garment = it) }

    private fun direction(ideas: List<StyleIdeaDto>) = StyleDirectionDto(ideas = ideas)
}
