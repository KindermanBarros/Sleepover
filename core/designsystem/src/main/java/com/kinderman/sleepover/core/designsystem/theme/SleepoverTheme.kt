package com.kinderman.sleepover.core.designsystem.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Plum = darkColorScheme(
    background = Color(0xFF160F1D),
    surface = Color(0xFF160F1D),
    surfaceContainer = Color(0xFF261B30),
    surfaceContainerLow = Color(0xFF21172A),
    surfaceContainerHigh = Color(0xFF33243E),
    surfaceContainerHighest = Color(0xFF402D4A),
    surfaceVariant = Color(0xFF33243E),
    onSurface = Color(0xFFFFF4E7),
    onBackground = Color(0xFFFFF4E7),
    onSurfaceVariant = Color(0xFFCFBFD7),
    primary = Color(0xFFFFD08A),
    onPrimary = Color(0xFF381D09),
    primaryContainer = Color(0xFF57372A),
    onPrimaryContainer = Color(0xFFFFDEAB),
    secondary = Color(0xFFD9B8FF),
    secondaryContainer = Color(0xFF513369),
    onSecondaryContainer = Color(0xFFEBD8FF),
    outline = Color(0xFF9C88A7),
    outlineVariant = Color(0xFF54405F),
)

@Composable
fun SleepoverTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Plum, content = content)
}
