package org.hechura.app.domain

import org.hechura.app.model.LookItem

fun tapeFraction(value: Double, min: Double, max: Double): Float {
    val span = max - min
    if (span <= 0.0) return 0f
    return ((value - min) / span).toFloat().coerceIn(0f, 1f)
}

fun snapTape(value: Double, min: Double, max: Double, step: Double): Double {
    if (step <= 0.0) return value.coerceIn(min, max)
    return (kotlin.math.round(value / step) * step).coerceIn(min, max)
}

/** 0.02–0.98 so the before/after handle never sits on the photo edge. */
fun comparisonFraction(x: Float, width: Float): Float {
    if (width <= 0f) return 0.5f
    return (x / width).coerceIn(0.02f, 0.98f)
}

data class MirrorPage(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val isOriginal: Boolean,
    val look: LookItem? = null,
)

/** Original photo first, then each look, matching StyleMirrorItem on iOS. */
fun mirrorPages(originalUrl: String, looks: List<LookItem>): List<MirrorPage> =
    listOf(MirrorPage(id = "original", name = "", imageUrl = originalUrl, isOriginal = true)) +
        looks.map { look ->
            MirrorPage(
                id = look.id,
                name = look.name,
                imageUrl = look.finalImageUrl,
                isOriginal = false,
                look = look,
            )
        }
