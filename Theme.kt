package com.ah.virtualphonefarm.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Dark = darkColorScheme(
    primary = Color(0xFF5EEAD4),
    onPrimary = Color(0xFF042F2A),
    secondaryContainer = Color(0xFF1E3A45),
    onSecondaryContainer = Color(0xFFD5F5F0),
    background = Color(0xFF0B0F17),
    onBackground = Color(0xFFE6EAF2),
    surface = Color(0xFF0B0F17),
    onSurface = Color(0xFFE6EAF2),
    surfaceVariant = Color(0xFF1A2130),
    onSurfaceVariant = Color(0xFF9AA6BA),
    surfaceContainer = Color(0xFF121826),
    surfaceContainerHigh = Color(0xFF171E2D),
    surfaceContainerHighest = Color(0xFF1A2130),
)

private val Light = lightColorScheme(
    primary = Color(0xFF0F766E),
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2A),
)

object StatusColors {
    val good = Color(0xFF22C55E)
    val busy = Color(0xFF3B82F6)
    val pending = Color(0xFFF59E0B)
    val bad = Color(0xFFEF4444)
    val idle = Color(0xFF64748B)
}

@Composable
fun FarmTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
