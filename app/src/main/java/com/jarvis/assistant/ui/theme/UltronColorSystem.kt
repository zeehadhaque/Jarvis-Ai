package com.jarvis.assistant.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object UltronPalette {
    val ObsidianDeep = Color(0xFF030509)
    val CarbonPanel = Color(0xFF0A0F1D)
    val ElevatedHud = Color(0xFF10182C)
    val CrimsonCore = Color(0xFFFF2A3C)
    val ElectricCyan = Color(0xFF00F0FF)
    val PlasmaAmber = Color(0xFFFFB800)
    val EmeraldOk = Color(0xFF00E676)
    val TextPrimary = Color(0xFFF0F6FF)
    val TextMuted = Color(0xFF7D92B2)

    val CrimsonCyanBrush = Brush.horizontalGradient(listOf(CrimsonCore, ElectricCyan))
    val PanelGradient = Brush.verticalGradient(listOf(Color(0xE60D1426), Color(0xF2060A14)))
}

val AmberWarning = UltronPalette.PlasmaAmber
val GlassSurface = UltronPalette.CarbonPanel
val GlassBorderBrush = UltronPalette.CrimsonCyanBrush
val DeepSpaceNavy = UltronPalette.ElevatedHud
val TextPrimary = UltronPalette.TextPrimary
val TextSecondary = UltronPalette.TextMuted
val NeonEmerald = UltronPalette.EmeraldOk
val CrimsonPulse = UltronPalette.CrimsonCore
val ArcCyan = UltronPalette.ElectricCyan
val HoloViolet = UltronPalette.CrimsonCore
val VoidBlack = UltronPalette.ObsidianDeep

val UltronDarkScheme = darkColorScheme(
    primary = UltronPalette.CrimsonCore,
    secondary = UltronPalette.ElectricCyan,
    tertiary = UltronPalette.PlasmaAmber,
    background = UltronPalette.ObsidianDeep,
    surface = UltronPalette.CarbonPanel,
    onPrimary = Color.White,
    onSecondary = Color.Black,
    onBackground = UltronPalette.TextPrimary,
    onSurface = UltronPalette.TextPrimary
)
