package dev.koboldkrhono.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.koboldkrhono.R

/** Amber on black, as seen in the back of a cave. Kobolds (tertiary) are green. */
private val Cave = darkColorScheme(
    primary = Color(0xFFFFB000), onPrimary = Color(0xFF14100A),
    secondary = Color(0xFFFFB000), onSecondary = Color(0xFF14100A),
    tertiary = Color(0xFF7DF08F), onTertiary = Color(0xFF14100A),
    background = Color(0xFF100D08), onBackground = Color(0xFFFFDDA6),
    onSurface = Color(0xFFFFDDA6), onSurfaceVariant = Color(0xFFC79F64),
    outline = Color(0xFF8F6D3A), outlineVariant = Color(0xFF5C4725),
    error = Color(0xFFFF8370), onError = Color(0xFF14100A),
).flat(Color(0xFF100D08))

/** Ink on parchment, for reading in sunlight. */
private val Daylight = lightColorScheme(
    primary = Color(0xFF943600), onPrimary = Color(0xFFF7EED9),
    secondary = Color(0xFF943600), onSecondary = Color(0xFFF7EED9),
    tertiary = Color(0xFF1C6230), onTertiary = Color(0xFFF7EED9),
    background = Color(0xFFF7EED9), onBackground = Color(0xFF26180B),
    onSurface = Color(0xFF26180B), onSurfaceVariant = Color(0xFF674F2F),
    outline = Color(0xFF8A7048), outlineVariant = Color(0xFFC4AE84),
    error = Color(0xFFA81D0D), onError = Color(0xFFF7EED9),
).flat(Color(0xFFF7EED9))

/** A terminal has one background: every surface shares it. */
private fun ColorScheme.flat(ground: Color) = copy(
    surface = ground, surfaceVariant = ground, surfaceContainerLowest = ground, surfaceContainerLow = ground,
    surfaceContainer = ground, surfaceContainerHigh = ground, surfaceContainerHighest = ground,
)

private val Terminal = FontFamily(Font(R.font.vt323))

// VT323 draws small for its size, so everything runs a few points larger than Material's defaults.
private fun text(size: Int) = TextStyle(
    fontFamily = Terminal, fontWeight = FontWeight.Normal, fontSize = size.sp, lineHeight = (size * 1.1).sp,
)

private val Type = Typography(
    displayLarge = text(120), displayMedium = text(80), displaySmall = text(56),
    headlineLarge = text(44), headlineMedium = text(40), headlineSmall = text(30),
    titleLarge = text(30), titleMedium = text(24), titleSmall = text(20),
    bodyLarge = text(22), bodyMedium = text(20), bodySmall = text(18),
    labelLarge = text(20), labelMedium = text(18), labelSmall = text(18),
)

private val Square = RoundedCornerShape(0.dp)

@Composable
fun KrhonoTheme(daylight: Boolean = false, content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (daylight) Daylight else Cave,
    shapes = Shapes(Square, Square, Square, Square, Square),
    typography = Type,
    content = content,
)
