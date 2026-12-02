package org.hechura.app.domain

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

data class Rgb(val red: Double, val green: Double, val blue: Double)

/** RGB in 0..1 from "#RRGGBB", "RRGGBB" or a 3-digit shorthand. */
fun parseHexColor(hex: String?): Rgb? {
    var value = hex?.trim().orEmpty()
    if (value.isEmpty()) return null
    if (value.startsWith("#")) value = value.substring(1)
    if (value.length == 3) {
        value = value.map { "$it$it" }.joinToString("")
    }
    if (value.length != 6) return null
    val int = value.toLongOrNull(16) ?: return null
    return Rgb(
        red = ((int shr 16) and 0xFF) / 255.0,
        green = ((int shr 8) and 0xFF) / 255.0,
        blue = (int and 0xFF) / 255.0,
    )
}

/** "1,200" with Mexican grouping. */
fun mxnAmount(value: Double): String {
    val formatter = NumberFormat.getIntegerInstance(Locale("es", "MX"))
    formatter.isGroupingUsed = true
    formatter.maximumFractionDigits = 0
    return formatter.format(value.roundToInt())
}

/**
 * "$700–1,200 MXN", "$500 MXN", or a one-sided "Desde"/"Hasta" range.
 * Zero or negative bounds count as missing, matching the iOS helper.
 */
fun mxnRangeLabel(
    min: Double?,
    max: Double?,
    fromPrefix: String = "Desde",
    upToPrefix: String = "Hasta",
): String? {
    val lo = min?.takeIf { it > 0 }
    val hi = max?.takeIf { it > 0 }
    return when {
        lo != null && hi != null && lo.roundToInt() == hi.roundToInt() ->
            "$${mxnAmount(lo)} MXN"
        lo != null && hi != null ->
            "$${mxnAmount(minOf(lo, hi))}\u2013${mxnAmount(maxOf(lo, hi))} MXN"
        lo != null -> "$fromPrefix $${mxnAmount(lo)} MXN"
        hi != null -> "$upToPrefix $${mxnAmount(hi)} MXN"
        else -> null
    }
}

/** Strips markdown emphasis and an appended "Precio: $…" note from stylist copy. */
fun cleanStylistCopy(text: String): String {
    var cleaned = text.replace(
        Regex("""\*{0,2}\s*Precio:\s*\$?\s*[\d.,]+\s*(MXN)?\s*\.?\s*\*{0,2}""", RegexOption.IGNORE_CASE),
        "",
    )
    cleaned = cleaned.replace("**", "").replace("__", "")
    cleaned = cleaned.replace(Regex("""[ \t]{2,}"""), " ")
    return cleaned.trim()
}

fun planName(summary: String, fallback: String, maxLength: Int = 40): String {
    val cleaned = cleanStylistCopy(summary)
    val sentence = cleaned
        .split(*".!?\n".toCharArray())
        .firstOrNull()
        ?.trim()
        .orEmpty()
    if (sentence.isEmpty() || sentence.length > maxLength) return fallback
    return sentence
}
