package dev.koboldkrhono.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFFB93D0A), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCCC), onPrimaryContainer = Color(0xFF3A1000),
    secondary = Color(0xFF7A4A33), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3DDD2), onSecondaryContainer = Color(0xFF3A1F12),
    background = Color(0xFFFAF8F5), onBackground = Color(0xFF1F1B18),
    surface = Color(0xFFFAF8F5), onSurface = Color(0xFF1F1B18),
    surfaceVariant = Color(0xFFEDE7E1), onSurfaceVariant = Color(0xFF5A524B),
    surfaceContainer = Color(0xFFF1ECE6), surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEDE7E1), surfaceContainerHighest = Color(0xFFE6DFD8),
    outline = Color(0xFF8A8078), outlineVariant = Color(0xFFD9D0C7),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFF8A57), onPrimary = Color(0xFF3A1000),
    primaryContainer = Color(0xFF6B2606), onPrimaryContainer = Color(0xFFFFDCCC),
    secondary = Color(0xFFE7BDA9), onSecondary = Color(0xFF3A1F12),
    secondaryContainer = Color(0xFF4A3226), onSecondaryContainer = Color(0xFFFFDCCC),
    background = Color(0xFF161412), onBackground = Color(0xFFEFE9E3),
    surface = Color(0xFF161412), onSurface = Color(0xFFEFE9E3),
    surfaceVariant = Color(0xFF35302B), onSurfaceVariant = Color(0xFFBDB3AA),
    surfaceContainer = Color(0xFF1F1C19), surfaceContainerLow = Color(0xFF211E1B),
    surfaceContainerHigh = Color(0xFF2A2622), surfaceContainerHighest = Color(0xFF35302B),
    outline = Color(0xFF948A81), outlineVariant = Color(0xFF453F39),
)

@Composable
fun KrhonoTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
