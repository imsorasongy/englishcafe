package com.englishroad.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object SunsetColors {
    val NightDeep = Color(0xFF141836)
    val NightBg = Color(0xFF1B2044)
    val CardBg = Color(0xFF2A3163)
    val CardBgElevated = Color(0xFF333B75)
    val CardBorder = Color(0xFF424C8C)
    val LanternOrange = Color(0xFFFFB86B)
    val LanternPink = Color(0xFFFF7AA8)
    val TextPrimary = Color(0xFFF6F4FA)
    val TextSecondary = Color(0xFFB5BCD9)
    val TextMuted = Color(0xFF838CB5)
    val SuccessMint = Color(0xFF6CE5B1)
    val WarningCoral = Color(0xFFFF857A)
    val SoftSky = Color(0xFF8EA8FF)

    val LanternBrush = Brush.horizontalGradient(
        colors = listOf(LanternOrange, LanternPink)
    )

    val NightSkyBrush = Brush.verticalGradient(
        colors = listOf(NightDeep, NightBg, Color(0xFF222854))
    )
}

private val SunsetColorScheme = darkColorScheme(
    primary = SunsetColors.LanternOrange,
    onPrimary = Color(0xFF221830),
    secondary = SunsetColors.LanternPink,
    onSecondary = Color(0xFF221830),
    background = SunsetColors.NightBg,
    onBackground = SunsetColors.TextPrimary,
    surface = SunsetColors.CardBg,
    onSurface = SunsetColors.TextPrimary,
    surfaceVariant = SunsetColors.CardBgElevated,
    onSurfaceVariant = SunsetColors.TextSecondary,
    outline = SunsetColors.CardBorder,
    error = SunsetColors.WarningCoral
)

private val SunsetTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 28.sp,
        color = SunsetColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 24.sp,
        color = SunsetColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 22.sp,
        color = SunsetColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp,
        color = SunsetColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.sp,
        color = SunsetColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 16.sp,
        color = SunsetColors.TextPrimary
    )
)

@Composable
fun EnglishRoadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SunsetColorScheme,
        typography = SunsetTypography,
        content = content
    )
}
