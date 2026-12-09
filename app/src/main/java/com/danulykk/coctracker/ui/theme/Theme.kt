package com.danulykk.coctracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object CocColors {
    val BgRoot = Color(0xFF090C12)
    val BgCard = Color(0xFF121622)
    val BgCardElevated = Color(0xFF181D29)
    val BgChip = Color(0xFF1E2638)
    val Border = Color(0xFF263046)
    val BorderAccent = Color(0x66F59E0B)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val Amber = Color(0xFFF59E0B)
    val AmberBright = Color(0xFFFBBF24)
    val Cyan = Color(0xFF38BDF8)
    val Purple = Color(0xFFC084FC)
    val Green = Color(0xFF22C55E)
    val Red = Color(0xFFEF4444)
    val Goblin = Color(0xFF34D399)
    val NightBlue = Color(0xFF818CF8)

    val Shiny = Color(0xFF38BDF8)
    val Glowy = Color(0xFFC084FC)
    val Starry = Color(0xFFFACC15)
}

private val CocDarkScheme = darkColorScheme(
    primary = CocColors.Amber,
    onPrimary = Color(0xFF090C12),
    primaryContainer = Color(0xFF3B2806),
    onPrimaryContainer = CocColors.AmberBright,
    secondary = CocColors.Cyan,
    onSecondary = Color(0xFF061A26),
    secondaryContainer = Color(0xFF0C2A3E),
    onSecondaryContainer = CocColors.Cyan,
    tertiary = CocColors.Purple,
    onTertiary = Color(0xFF1F0A33),
    background = CocColors.BgRoot,
    onBackground = CocColors.TextPrimary,
    surface = CocColors.BgCard,
    onSurface = CocColors.TextPrimary,
    surfaceVariant = CocColors.BgCardElevated,
    onSurfaceVariant = CocColors.TextSecondary,
    outline = CocColors.Border,
    error = CocColors.Red,
    onError = Color.White
)

private val CocTypography = Typography(
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
)

@Composable
fun CoCTrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CocDarkScheme,
        typography = CocTypography,
        content = content
    )
}
