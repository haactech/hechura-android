package org.hechura.app.domain

import org.hechura.app.model.StyleDirectionDto

/**
 * The ideas the stylist already proposed, plus what the person marked and wrote.
 * A recommendation must not throw this away: changing a pick reuses the same photo.
 */
data class SelectionMemory(
    val direction: StyleDirectionDto? = null,
    val selectedIdeaIds: Set<String> = emptySet(),
    val comment: String = "",
)

/**
 * A preview turn replaces the ideas. Any other turn (the recommendation included)
 * keeps the last preview, the marks and the comment.
 *
 * When the new preview is the same nine ideas, marks stay unless the server
 * echoes `selected` / `feedback`. A different proposal starts unmarked.
 */
fun rememberSelection(
    current: SelectionMemory,
    preview: Boolean,
    incoming: StyleDirectionDto?,
): SelectionMemory {
    if (!preview) return current
    val next = incoming ?: StyleDirectionDto()
    val previousIds = current.direction?.ideas?.map { it.id }
    val sameIdeas = previousIds != null && previousIds == next.ideas.map { it.id }
    val selected = when {
        next.selected != null -> next.selected.toSet()
        sameIdeas -> current.selectedIdeaIds
        else -> emptySet()
    }
    val comment = when {
        next.feedback != null -> next.feedback
        sameIdeas -> current.comment
        else -> ""
    }
    return SelectionMemory(direction = next, selectedIdeaIds = selected, comment = comment)
}

/** The recommendation screen can reopen the ideas only after they were shown. */
fun canReviseSelection(recommendationReady: Boolean, direction: StyleDirectionDto?): Boolean =
    recommendationReady && !direction?.ideas.isNullOrEmpty()

/**
 * The API answers 409 `no style preview is waiting for a selection` when a
 * second `idea_selection` arrives after the recommendation. The ideas stay
 * on screen either way.
 */
fun isStalePreviewSelection(status: Int, body: String): Boolean =
    status == 409 && body.contains("no style preview is waiting for a selection")
