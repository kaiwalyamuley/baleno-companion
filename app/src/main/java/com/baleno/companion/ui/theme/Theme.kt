package com.baleno.companion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

// Premium dark cockpit look: near-black, glass panels, a warm red→copper signature accent.
val Accent = Color(0xFFFF4B3E)
val Accent2 = Color(0xFFFF9A3C)
val Cyan = Color(0xFF3FD0FF)
val Good = Color(0xFF34D399)
val Warn = Color(0xFFFFB547)
val Bad = Color(0xFFFF4B5C)
val Ink = Color(0xFF06080C)
val Muted = Color(0xFF8B95A5)
val TextHi = Color(0xFFECEFF4)

val AccentBrush = Brush.horizontalGradient(listOf(Accent, Accent2))

private val CarColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    secondary = Cyan,
    onSecondary = Ink,
    tertiary = Accent2,
    background = Ink,
    onBackground = TextHi,
    surface = Color(0xFF10141B),
    onSurface = TextHi,
    surfaceVariant = Color(0xFF1A2029),
    onSurfaceVariant = Muted,
    surfaceContainerHigh = Color(0xFF151A22),
    outline = Color(0x33FFFFFF),
    error = Bad,
)

private val base = Typography()
private val CarTypography = Typography(
    headlineSmall = base.headlineSmall.copy(fontSize = 26.sp),
    titleLarge = base.titleLarge.copy(fontSize = 24.sp),
    titleMedium = base.titleMedium.copy(fontSize = 20.sp),
    bodyLarge = base.bodyLarge.copy(fontSize = 20.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 17.sp),
    labelLarge = base.labelLarge.copy(fontSize = 17.sp),
    labelMedium = base.labelMedium.copy(fontSize = 14.sp),
)

@Composable
fun BalenoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = CarColors, typography = CarTypography, content = content)
}
