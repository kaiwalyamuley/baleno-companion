package com.baleno.companion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

val Good = Color(0xFF66BB6A)
val Warn = Color(0xFFFFB74D)
val Bad = Color(0xFFEF5350)

private val CarColors = darkColorScheme(
    primary = Color(0xFF4FC3F7),
    onPrimary = Color(0xFF00222E),
    secondary = Color(0xFF81C784),
    tertiary = Color(0xFFFFB74D),
    background = Color(0xFF0B0F14),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF151B23),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF1E2630),
    onSurfaceVariant = Color(0xFF9AA7B4),
    error = Bad,
)

// Bigger than phone defaults: readable at arm's length, at a glance.
private val base = Typography()
private val CarTypography = Typography(
    headlineSmall = base.headlineSmall.copy(fontSize = 26.sp),
    titleLarge = base.titleLarge.copy(fontSize = 24.sp),
    titleMedium = base.titleMedium.copy(fontSize = 20.sp),
    bodyLarge = base.bodyLarge.copy(fontSize = 20.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 18.sp),
    labelLarge = base.labelLarge.copy(fontSize = 18.sp),
    labelMedium = base.labelMedium.copy(fontSize = 15.sp),
)

@Composable
fun BalenoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = CarColors, typography = CarTypography, content = content)
}
