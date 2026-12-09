package com.example.qrscanner.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Brand colours (also used where a fixed colour is needed, e.g. on the camera preview)
val Teal700 = Color(0xFF0F766E)
val Teal400 = Color(0xFF2DD4BF)
val Teal100 = Color(0xFFCCFBF1)
val Teal950 = Color(0xFF042F2E)
val CameraBackground = Color(0xFF121816)

private val LightColors = lightColorScheme(
    primary = Teal700,
    onPrimary = Color.White,
    primaryContainer = Teal100,
    onPrimaryContainer = Teal950,
    secondary = Color(0xFF1D4ED8),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = Color(0xFF9D174D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFCE7F3),
    onTertiaryContainer = Color(0xFF831843),
    background = Color(0xFFF7F8F7),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFF7F8F7),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE7EAE8),
    onSurfaceVariant = Color(0xFF4B5563),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF0F2F1),
    surfaceContainerHigh = Color(0xFFEBEEEC),
    surfaceContainerHighest = Color(0xFFE4E8E6),
    outline = Color(0xFF9CA3AF),
    outlineVariant = Color(0xFFE5E7EB),
    error = Color(0xFFB91C1C),
)

private val DarkColors = darkColorScheme(
    primary = Teal400,
    onPrimary = Teal950,
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Teal100,
    secondary = Color(0xFF93C5FD),
    onSecondary = Color(0xFF172554),
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = Color(0xFFF9A8D4),
    onTertiary = Color(0xFF500724),
    tertiaryContainer = Color(0xFF831843),
    onTertiaryContainer = Color(0xFFFCE7F3),
    background = Color(0xFF111413),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF111413),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF2A302E),
    onSurfaceVariant = Color(0xFFC4C9C7),
    surfaceContainerLowest = Color(0xFF0C0F0E),
    surfaceContainerLow = Color(0xFF1B201E),
    surfaceContainer = Color(0xFF1F2422),
    surfaceContainerHigh = Color(0xFF262B29),
    surfaceContainerHighest = Color(0xFF2E3432),
    outline = Color(0xFF6B7280),
    outlineVariant = Color(0xFF374151),
    error = Color(0xFFF87171),
)

/** Turns any dark scheme into a pure-black one for AMOLED screens. */
private fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0B),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF181818),
    surfaceContainerHighest = Color(0xFF202020),
    surfaceVariant = Color(0xFF1A1A1A),
)

/** Lets screens know whether the app is currently dark (the system setting may differ). */
val LocalDarkTheme = staticCompositionLocalOf { false }

@Composable
fun QrScannerTheme(
    darkTheme: Boolean,
    amoled: Boolean = false,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    val scheme = if (darkTheme && amoled) base.toAmoled() else base
    androidx.compose.runtime.CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

