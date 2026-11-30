@file:OptIn(ExperimentalTextApi::class)

package com.baleno.companion.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.baleno.companion.R

// ── Brand colours (same in day and night) ──
val Accent = Color(0xFFFF4B3E)
val Accent2 = Color(0xFFFF9A3C)
val Cyan = Color(0xFF3FD0FF)
val Good = Color(0xFF22C38E)
val Warn = Color(0xFFF5A524)
val Bad = Color(0xFFFF4B5C)
val Ink = Color(0xFF06080C)
val Violet = Color(0xFF8B5CF6)
val AccentBrush = Brush.horizontalGradient(listOf(Accent, Accent2))

// ── Fonts: Orbitron (digits/headings), Rajdhani (labels/titles), Roboto (body) ──
val Orbitron = FontFamily(
    Font(R.font.orbitron, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.orbitron, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.orbitron, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.orbitron, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)
val Rajdhani = FontFamily(
    Font(R.font.rajdhani_medium, FontWeight.Medium),
    Font(R.font.rajdhani_bold, FontWeight.Bold),
)

/** Colours that change between day (light) and night (dark). */
@Immutable
data class CarPalette(
    val dark: Boolean,
    val bg: Color,
    val text: Color,
    val muted: Color,
    val info: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val track: Color,
    val tick: Color,
    val tickMinor: Color,
    val chip: Color,
    val rail: Color,
    val glow: Float,
)

val NightPalette = CarPalette(
    dark = true,
    bg = Ink,
    text = Color(0xFFECEFF4),
    muted = Color(0xFF8B95A5),
    info = Cyan,
    glassTop = Color(0x26FFFFFF),
    glassBottom = Color(0x0AFFFFFF),
    borderTop = Color(0x59FFFFFF),
    borderBottom = Color(0x0DFFFFFF),
    track = Color(0x1AFFFFFF),
    tick = Color(0x99FFFFFF),
    tickMinor = Color(0x40FFFFFF),
    chip = Color(0x1FFFFFFF),
    rail = Color(0x59000000),
    glow = 1f,
)

val DayPalette = CarPalette(
    dark = false,
    bg = Color(0xFFE8ECF1),
    text = Color(0xFF0F1620),
    muted = Color(0xFF5E6A7A),
    info = Color(0xFF0A84C6),
    glassTop = Color(0xC7FFFFFF),
    glassBottom = Color(0x73FFFFFF),
    borderTop = Color(0xF2FFFFFF),
    borderBottom = Color(0x1A0F1620),
    track = Color(0x1A0F1620),
    tick = Color(0x990F1620),
    tickMinor = Color(0x330F1620),
    chip = Color(0x140F1620),
    rail = Color(0x99FFFFFF),
    glow = 0.6f,
)

val LocalPalette = compositionLocalOf { NightPalette }

/** Shortcuts for the current day/night palette. */
val Muted: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.muted
val TextHi: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.text

private val NightScheme = darkColorScheme(
    primary = Accent, onPrimary = Color.White,
    secondary = Cyan, onSecondary = Ink, tertiary = Accent2,
    background = NightPalette.bg, onBackground = NightPalette.text,
    surface = Color(0xFF10141B), onSurface = NightPalette.text,
    surfaceVariant = Color(0xFF1A2029), onSurfaceVariant = NightPalette.muted,
    surfaceContainerHigh = Color(0xFF151A22),
    outline = Color(0x33FFFFFF), error = Bad,
)

private val DayScheme = lightColorScheme(
    primary = Accent, onPrimary = Color.White,
    secondary = DayPalette.info, onSecondary = Color.White, tertiary = Accent2,
    background = DayPalette.bg, onBackground = DayPalette.text,
    surface = Color.White, onSurface = DayPalette.text,
    surfaceVariant = Color(0xFFDDE3EA), onSurfaceVariant = DayPalette.muted,
    surfaceContainerHigh = Color(0xFFF4F6F9),
    outline = Color(0x330F1620), error = Bad,
)

private val base = Typography()
private val CarTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Orbitron),
    headlineSmall = base.headlineSmall.copy(fontFamily = Orbitron, fontWeight = FontWeight.Medium, fontSize = 22.sp),
    titleLarge = base.titleLarge.copy(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 26.sp),
    titleMedium = base.titleMedium.copy(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 21.sp),
    bodyLarge = base.bodyLarge.copy(fontSize = 19.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 16.sp),
    labelLarge = base.labelLarge.copy(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 18.sp),
    labelMedium = base.labelMedium.copy(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 15.sp),
)

@Composable
private fun animatedPalette(target: CarPalette): CarPalette {
    val spec = tween<Color>(1500)
    return CarPalette(
        dark = target.dark,
        bg = animateColorAsState(target.bg, spec, label = "bg").value,
        text = animateColorAsState(target.text, spec, label = "text").value,
        muted = animateColorAsState(target.muted, spec, label = "muted").value,
        info = animateColorAsState(target.info, spec, label = "info").value,
        glassTop = animateColorAsState(target.glassTop, spec, label = "glassTop").value,
        glassBottom = animateColorAsState(target.glassBottom, spec, label = "glassBottom").value,
        borderTop = animateColorAsState(target.borderTop, spec, label = "borderTop").value,
        borderBottom = animateColorAsState(target.borderBottom, spec, label = "borderBottom").value,
        track = animateColorAsState(target.track, spec, label = "track").value,
        tick = animateColorAsState(target.tick, spec, label = "tick").value,
        tickMinor = animateColorAsState(target.tickMinor, spec, label = "tickMinor").value,
        chip = animateColorAsState(target.chip, spec, label = "chip").value,
        rail = animateColorAsState(target.rail, spec, label = "rail").value,
        glow = target.glow,
    )
}

/** [dark] = night look. Colours cross-fade over 1.5 s when it switches. */
@Composable
fun BalenoTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    val palette = animatedPalette(if (dark) NightPalette else DayPalette)
    MaterialTheme(colorScheme = if (dark) NightScheme else DayScheme, typography = CarTypography) {
        // Default text/icon colour for everything not on a Material surface.
        CompositionLocalProvider(LocalPalette provides palette, LocalContentColor provides palette.text, content = content)
    }
}
