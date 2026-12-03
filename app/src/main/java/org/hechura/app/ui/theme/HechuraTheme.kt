package org.hechura.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Port of DesignSystem/Tokens.swift — "sastrería mexicana", warm dark. */
object HechuraColors {
    val Bg = Color(0xFF171412)
    val Surface = Color(0xFF211C19)
    val SurfaceRaised = Color(0xFF2A2420)
    val Stroke = Color(0xFF3A322D)
    val StrokeStrong = Color(0xFF5A4E46)
    val TextPrimary = Color(0xFFEDE4DC)
    val TextSecondary = Color(0xFFA69789)
    val TextTertiary = Color(0xFF8E8077)
    val Accent = Color(0xFFC27A4A)
    val AccentPressed = Color(0xFFA86638)
    val AccentSoft = Color(0x1FC27A4A)
    val OnAccent = Color(0xFF171412)
    val Brass = Color(0xFFB8925A)
    val Success = Color(0xFF8DA27A)
    val Warning = Color(0xFFE0A54E)
    val Danger = Color(0xFFE07A6E)
}

private val ColorScheme = darkColorScheme(
    primary = HechuraColors.Accent,
    onPrimary = HechuraColors.OnAccent,
    background = HechuraColors.Bg,
    onBackground = HechuraColors.TextPrimary,
    surface = HechuraColors.Surface,
    onSurface = HechuraColors.TextPrimary,
    surfaceVariant = HechuraColors.SurfaceRaised,
    outline = HechuraColors.Stroke,
    error = HechuraColors.Danger,
    onError = HechuraColors.OnAccent,
)

private val HechuraTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        color = HechuraColors.TextPrimary,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        color = HechuraColors.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        color = HechuraColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = HechuraColors.TextPrimary,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = HechuraColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = HechuraColors.TextSecondary,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        color = HechuraColors.TextPrimary,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 1.2.sp,
        color = HechuraColors.TextTertiary,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        color = HechuraColors.TextTertiary,
    ),
)

@Composable
fun HechuraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ColorScheme,
        typography = HechuraTypography,
        content = content,
    )
}
