package org.hechura.app.domain

/** Which camera takes the full-body photo. The back camera stays the default. */
enum class CaptureLens {
    BACK,
    FRONT,
    ;

    fun toggled(): CaptureLens = if (this == BACK) FRONT else BACK

    fun stored(): String = if (this == FRONT) FRONT_VALUE else BACK_VALUE

    companion object {
        const val BACK_VALUE = "back"
        const val FRONT_VALUE = "front"

        fun fromStored(raw: String?): CaptureLens =
            if (raw == FRONT_VALUE) FRONT else BACK
    }
}

/**
 * Keep the saved choice when that camera exists. Otherwise use the one that
 * does, so a phone with a single camera still opens.
 */
fun availableLens(requested: CaptureLens, hasFront: Boolean, hasBack: Boolean): CaptureLens = when {
    requested == CaptureLens.FRONT && hasFront -> CaptureLens.FRONT
    requested == CaptureLens.BACK && hasBack -> CaptureLens.BACK
    hasBack -> CaptureLens.BACK
    hasFront -> CaptureLens.FRONT
    else -> requested
}
