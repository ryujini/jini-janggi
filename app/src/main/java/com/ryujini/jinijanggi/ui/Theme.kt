package com.ryujini.jinijanggi.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Ink {
    val night = Color(0xFF0E1511)
    val nightSoft = Color(0xFF15211A)
    val card = Color(0xFF1A2720)
    val cardLine = Color(0xFF2C4033)
    val gold = Color(0xFFD9B56E)
    val goldDeep = Color(0xFFA9832F)
    val cream = Color(0xFFF3E7CD)
    val muted = Color(0xFF9DB0A2)

    val cho = Color(0xFF1C6B57)
    val han = Color(0xFFA62B2A)

    val woodLight = Color(0xFFF2DDB4)
    val woodFace = Color(0xFFE7C692)
    val woodFaceDark = Color(0xFFD3A96E)
    val woodEdge = Color(0xFF7B5531)
    val woodFrame = Color(0xFF5B3A20)
    val woodFrameLight = Color(0xFF7A5231)
}

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        letterSpacing = 2.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp
    )
)

private val AppColors = darkColorScheme(
    primary = Ink.gold,
    onPrimary = Color(0xFF20180A),
    secondary = Color(0xFF7FB69C),
    onSecondary = Ink.night,
    background = Ink.night,
    onBackground = Ink.cream,
    surface = Ink.card,
    onSurface = Ink.cream,
    surfaceVariant = Ink.nightSoft,
    onSurfaceVariant = Ink.muted,
    outline = Ink.cardLine,
    error = Color(0xFFE38C8A)
)

@Composable
fun JiniJanggiTheme(content: @Composable () -> Unit) {
    @Suppress("UNUSED_EXPRESSION")
    isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = AppColors,
        typography = AppTypography,
        content = content
    )
}
