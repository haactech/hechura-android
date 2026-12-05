package org.hechura.app.domain

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * How far the phone may lean before a full-body photo is from below or from
 * above. [CLEAR_DEGREES] is tighter so the warning does not flicker on the edge.
 */
object TiltConfig {
    const val BLOCK_DEGREES = 25f
    const val CLEAR_DEGREES = 18f
}

/**
 * Pitch in degrees from an upright portrait phone. 0 looks straight ahead.
 * Positive looks up (the photo is from below). Negative looks down.
 * Returns null when the reading is too small to be gravity.
 */
fun pitchFromVerticalDegrees(x: Float, y: Float, z: Float): Float? {
    val magnitude = sqrt(x * x + y * y + z * z)
    if (magnitude < 1f) return null
    return Math.toDegrees(atan2(z.toDouble(), y.toDouble())).toFloat()
}

/** Blocks the countdown while the phone is too far from vertical, with hysteresis. */
class TiltGate(
    private val blockAt: Float = TiltConfig.BLOCK_DEGREES,
    private val clearAt: Float = TiltConfig.CLEAR_DEGREES,
) {
    var blocked: Boolean = false
        private set

    fun onPitch(degrees: Float): Boolean {
        val lean = abs(degrees)
        blocked = if (blocked) lean > clearAt else lean > blockAt
        return blocked
    }

    fun reset() {
        blocked = false
    }
}
