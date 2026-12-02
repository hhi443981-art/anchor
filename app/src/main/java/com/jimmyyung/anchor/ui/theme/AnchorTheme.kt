package com.jimmyyung.anchor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

private val Pine = Color(0xFF1E4A42)
private val PineSoft = Color(0xFF8FBFB2)
private val Paper = Color(0xFFF3EFE6)
private val PaperDark = Color(0xFF121311)
private val Ink = Color(0xFF1C1915)
private val InkDark = Color(0xFFF3EDE3)
private val Muted = Color(0xFF5E584F)
private val MutedDark = Color(0xFFB7AFA3)
private val Surface = Color(0xFFFFFCF8)
private val SurfaceDark = Color(0xFF1C1B18)
private val SurfaceTint = Color(0xFFE6F1ED)
private val SurfaceTintDark = Color(0xFF24302C)
private val Line = Color(0xFFE3DBD0)
private val LineDark = Color(0xFF34322C)
private val Clay = Color(0xFF8E4634)

private val LightColors = lightColorScheme(
    primary = Pine,
    onPrimary = Color(0xFFF6F3EC),
    primaryContainer = SurfaceTint,
    onPrimaryContainer = Pine,
    secondary = Pine,
    onSecondary = Color(0xFFF6F3EC),
    background = Paper,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    surfaceVariant = SurfaceTint,
    onSurfaceVariant = Muted,
    outline = Line,
    error = Clay,
    onError = Color(0xFFFFF8F5),
)

private val DarkColors = darkColorScheme(
    primary = PineSoft,
    onPrimary = Color(0xFF102824),
    primaryContainer = SurfaceTintDark,
    onPrimaryContainer = PineSoft,
    secondary = PineSoft,
    onSecondary = Color(0xFF102824),
    background = PaperDark,
    onBackground = InkDark,
    surface = SurfaceDark,
    onSurface = InkDark,
    surfaceVariant = SurfaceTintDark,
    onSurfaceVariant = MutedDark,
    outline = LineDark,
    error = Color(0xFFE7B2A4),
    onError = Color(0xFF2A1410),
)

private val AnchorTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 84.sp,
        lineHeight = 88.sp,
        letterSpacing = (-1.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 34.sp,
        lineHeight = 40.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 34.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 26.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 20.sp,
    ),
)

private val AnchorShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AnchorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AnchorTypography,
        shapes = AnchorShapes,
        content = content,
    )
}
