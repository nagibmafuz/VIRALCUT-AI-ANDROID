package com.viralcut.ai.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object ViralCutColors {
    val DeepNavy = Color(0xFF090D16)
    val CharcoalSurface = Color(0xFF111827)
    val ElevatedSurface = Color(0xFF1A2236)
    val CardBorder = Color(0xFF28334E)
    val ElectricViolet = Color(0xFF7C3AED)
    val ElectricPurple = Color(0xFFA855F7)
    val SoftLilac = Color(0xFFC084FC)
    val CyanAccent = Color(0xFF22D3EE)
    val SuccessGreen = Color(0xFF10B981)
    val WarningAmber = Color(0xFFF59E0B)
    val ErrorRed = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
}

private val ViralCutDarkScheme = darkColorScheme(
    primary = ViralCutColors.ElectricPurple,
    onPrimary = Color.White,
    primaryContainer = ViralCutColors.ElectricViolet,
    onPrimaryContainer = Color.White,
    secondary = ViralCutColors.CyanAccent,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = ViralCutColors.TextPrimary,
    tertiary = ViralCutColors.SoftLilac,
    background = ViralCutColors.DeepNavy,
    onBackground = ViralCutColors.TextPrimary,
    surface = ViralCutColors.CharcoalSurface,
    onSurface = ViralCutColors.TextPrimary,
    surfaceVariant = ViralCutColors.ElevatedSurface,
    onSurfaceVariant = ViralCutColors.TextSecondary,
    outline = ViralCutColors.CardBorder,
    error = ViralCutColors.ErrorRed,
    onError = Color.White
)

private val ViralCutTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun ViralCutTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ViralCutDarkScheme,
        typography = ViralCutTypography,
        content = content
    )
}
