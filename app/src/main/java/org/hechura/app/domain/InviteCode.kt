package org.hechura.app.domain

/**
 * Closed-test invite codes. "hech 7kq2-m9xa" and "HECH-7KQ2-M9XA" are the same
 * code. The value sent to the backend is grouped as HECH-XXXX-XXXX.
 */
object InviteCode {
    const val HEADER = "X-Invite-Code"
    const val LENGTH = 12

    fun normalized(raw: String): String =
        raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }

    fun formatted(raw: String): String {
        val clean = normalized(raw).take(LENGTH)
        return clean.chunked(4).joinToString("-")
    }

    fun isComplete(raw: String): Boolean = normalized(raw).length == LENGTH
}

enum class InviteOutcome {
    VALID,
    INVALID,
    UNREACHABLE,
}

enum class LimitKind {
    DAILY_SESSIONS,
    SPENDING,
}

/**
 * What to tell the person when the backend refuses for a reason they can
 * understand. Null for everything else (the UI then uses a generic message).
 */
fun limitKind(status: Int, body: String): LimitKind? {
    if (status != 429) return null
    return when {
        body.contains("daily session limit") -> LimitKind.DAILY_SESSIONS
        body.contains("spending limit") -> LimitKind.SPENDING
        else -> null
    }
}
