package com.vexel.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object VexelColors {
    val MainBackground = Color(0xFF0D0D0F)
    val SurfaceCard = Color(0xFF16161A)
    val ElevatedSurface = Color(0xFF1C1C21)
    val Border = Color(0xFF26262E)
    val PrimaryText = Color(0xFFF4F4F6)
    val SecondaryText = Color(0xFF8E8E98)
    val Accent = Color(0xFFE4E4E7)
    val Disabled = Color(0xFF51515A)
    val TimelineBackground = Color(0xFF111114)
}

private val VexelDarkColorScheme = darkColorScheme(
    primary = VexelColors.Accent,
    onPrimary = VexelColors.MainBackground,
    secondary = VexelColors.SecondaryText,
    onSecondary = VexelColors.MainBackground,
    background = VexelColors.MainBackground,
    onBackground = VexelColors.PrimaryText,
    surface = VexelColors.SurfaceCard,
    onSurface = VexelColors.PrimaryText,
    surfaceVariant = VexelColors.ElevatedSurface,
    onSurfaceVariant = VexelColors.SecondaryText,
    outline = VexelColors.Border,
    outlineVariant = VexelColors.Border
)

private val VexelTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.5.sp,
        color = VexelColors.PrimaryText
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
        color = VexelColors.PrimaryText
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        color = VexelColors.PrimaryText
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        color = VexelColors.PrimaryText
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.5.sp,
        color = VexelColors.SecondaryText
    )
)

@Composable
fun VexelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VexelDarkColorScheme,
        typography = VexelTypography,
        content = content
    )
}
