package com.jarvis.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val UltronVoid = Color(0xFF04060B)
val UltronSurface = Color(0xFF0A0F1C)
val UltronCrimson = Color(0xFFFF2A3C)
val UltronCyan = Color(0xFF00F0FF)
val UltronAmber = Color(0xFFFFB800)

private val UltronColorScheme = darkColorScheme(
    primary = UltronCrimson,
    secondary = UltronCyan,
    tertiary = UltronAmber,
    background = UltronVoid,
    surface = UltronSurface,
    onPrimary = Color.White,
    onSecondary = Color.Black,
    onBackground = Color(0xFFEAF2FF),
    onSurface = Color(0xFFEAF2FF)
)

@Composable
fun JarvisAssistantTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = UltronColorScheme,
        content = content
    )
}
