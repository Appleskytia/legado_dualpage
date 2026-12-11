package io.legado.app.ui.book.read.compose

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Low-contrast eye-care paper / e-ink color schemes for the Reader layer.
 *
 * Strictly decoupled from Android Dynamic Color (`legado-thumb-first-spec` Section 1.2)
 * so wallpaper saturation never bleeds into focused reading sessions.
 */
private val EyeCarePaperLightScheme = lightColorScheme(
    primary = Color(0xFF5D534A),
    onPrimary = Color(0xFFFAF6F0),
    primaryContainer = Color(0xFFE6DDD0),
    onPrimaryContainer = Color(0xFF2B241E),
    secondary = Color(0xFF6B6258),
    onSecondary = Color(0xFFFAF6F0),
    secondaryContainer = Color(0xFFEBE4D8),
    onSecondaryContainer = Color(0xFF2E2721),
    background = Color(0xFFF6F1E7),
    onBackground = Color(0xFF2B2621),
    surface = Color(0xFFF6F1E7),
    onSurface = Color(0xFF2B2621),
    surfaceVariant = Color(0xFFE7DFD2),
    onSurfaceVariant = Color(0xFF5C554C),
    surfaceContainerLowest = Color(0xFFFAF6EE),
    surfaceContainerLow = Color(0xFFF3ECE0),
    surfaceContainer = Color(0xFFECE4D6),
    surfaceContainerHigh = Color(0xFFE6DDD0),
    surfaceContainerHighest = Color(0xFFDFD5C6),
    outlineVariant = Color(0xFFCFC4B4),
)

private val EyeCareInkDarkScheme = darkColorScheme(
    primary = Color(0xFFC2B9AE),
    onPrimary = Color(0xFF1F1D1A),
    primaryContainer = Color(0xFF33302C),
    onPrimaryContainer = Color(0xFFE3DDD5),
    secondary = Color(0xFFA8A199),
    onSecondary = Color(0xFF1F1D1A),
    secondaryContainer = Color(0xFF2B2926),
    onSecondaryContainer = Color(0xFFDAD4CC),
    background = Color(0xFF161718),
    onBackground = Color(0xFFD6D2CC),
    surface = Color(0xFF161718),
    onSurface = Color(0xFFD6D2CC),
    surfaceVariant = Color(0xFF2A2B2D),
    onSurfaceVariant = Color(0xFF9C9892),
    surfaceContainerLowest = Color(0xFF111213),
    surfaceContainerLow = Color(0xFF1B1C1E),
    surfaceContainer = Color(0xFF202124),
    surfaceContainerHigh = Color(0xFF26282B),
    surfaceContainerHighest = Color(0xFF2E3034),
    outlineVariant = Color(0xFF3D3F43),
)

private val CalmReaderShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ReaderEyeCareTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) EyeCareInkDarkScheme else EyeCarePaperLightScheme,
        shapes = CalmReaderShapes,
        typography = Typography(),
        content = content,
    )
}
