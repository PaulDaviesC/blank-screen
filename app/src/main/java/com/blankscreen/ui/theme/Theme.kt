package com.blankscreen.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography

val BlankBlack = Color(0xFF000000)
val BlankWhite = Color(0xFFFFFFFF)
val BlankMuted = Color(0xFFB3B3B3)
val BlankDim = Color(0xFF8A8A8A)

private val ColorScheme = darkColorScheme(
    primary = BlankWhite,
    onPrimary = BlankBlack,
    secondary = BlankMuted,
    onSecondary = BlankBlack,
    background = BlankBlack,
    onBackground = BlankWhite,
    surface = BlankBlack,
    onSurface = BlankWhite,
    surfaceVariant = BlankBlack,
    onSurfaceVariant = BlankMuted,
    outline = BlankDim,
)

private val BlankTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 64.sp,
        letterSpacing = (-1).sp,
        color = BlankWhite,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        color = BlankWhite,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        color = BlankWhite,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        color = BlankMuted,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        color = BlankWhite,
    ),
)

@Composable
fun BlankScreenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ColorScheme,
        typography = BlankTypography,
        content = content,
    )
}
