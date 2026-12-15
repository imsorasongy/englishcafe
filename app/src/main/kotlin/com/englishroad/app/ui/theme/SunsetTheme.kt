package com.englishroad.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** 잉글리시 카페 색 (이름은 예전 그대로 둠) */
object SunsetColors {
    val NightDeep = Color(0xFF3B2A20)
    val NightBg = Color(0xFFF6ECDF)
    val CardBg = Color(0xFFFFFAF3)
    val CardBgElevated = Color(0xFFF3E3CF)
    val CardBorder = Color(0xFFEAD9C4)
    val LanternOrange = Color(0xFFC26B3A)
    val LanternPink = Color(0xFFD9884A)
    val TextPrimary = Color(0xFF3B2A20)
    val TextSecondary = Color(0xFF7A5F4B)
    val TextMuted = Color(0xFFA08A76)
    val SuccessMint = Color(0xFF3F9A72)
    val WarningCoral = Color(0xFFD0594A)
    val SoftSky = Color(0xFF5B7FB8)

    val LanternBrush = Brush.horizontalGradient(
        colors = listOf(Color(0xFFE3A35A), Color(0xFFC26B3A))
    )

    /** 하단 메뉴 등 진한 에스프레소 */
    val Espresso = Color(0xFF3B2A20)
    val Latte = Color(0xFFF3C48D)

    val NightSkyBrush = Brush.verticalGradient(
        colors = listOf(NightDeep, NightBg, Color(0xFF222854))
    )
}

private val SunsetColorScheme = lightColorScheme(
    primary = SunsetColors.LanternOrange,
    onPrimary = Color.White,
    secondary = SunsetColors.LanternPink,
    onSecondary = Color.White,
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
