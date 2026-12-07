package io.legado.app.ui.compose.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Same-hue dynamic color tokens derived from the active Material 3 color scheme.
 *
 * Follows the `thumb-first-expressive-ui` & Google AI-era hue-shifting principles:
 * - No hardcoded accent hex values; everything adapts cleanly to Dynamic Color and AMOLED pure black.
 * - Highlight glows gently shift hue toward neighboring spectrums while lifting luminance so they
 *   stay luminous rather than turning chalky.
 */
@Immutable
data class SameHueColors(
    val glowHighlight: Color,
    val deepConfirm: Color,
    val progressRingTrack: Color,
    val dormantDivider: Color,
)

val LocalSameHueColors = staticCompositionLocalOf {
    deriveSameHueColors(
        primary = Color(0xFF3F51B5),
        primaryContainer = Color(0xFFDDE1FF),
        outlineVariant = Color(0xFFC5C6D0),
        isDark = false,
    )
}

fun deriveSameHueColors(
    primary: Color,
    primaryContainer: Color,
    outlineVariant: Color,
    isDark: Boolean,
): SameHueColors {
    return SameHueColors(
        glowHighlight = deriveHueShiftedGlow(primary, liftFraction = if (isDark) 0.36f else 0.40f),
        deepConfirm = lerp(primaryContainer, Color.Black, 0.18f),
        progressRingTrack = primary.copy(alpha = if (isDark) 0.24f else 0.18f),
        dormantDivider = outlineVariant.copy(alpha = if (isDark) 0.35f else 0.45f),
    )
}

/**
 * Lifts luminance toward white while applying a subtle hue shift (+10 degrees in HSL)
 * so glowing edges and active rings remain vibrant instead of chalky.
 */
fun deriveHueShiftedGlow(
    primary: Color,
    liftFraction: Float = 0.38f,
    hueShiftDegrees: Float = 10f,
): Color {
    val lifted = lerp(primary, Color.White, liftFraction.coerceIn(0f, 1f))
    val hsl = rgbToHsl(lifted.red, lifted.green, lifted.blue)
    val shiftedHue = (hsl[0] + hueShiftDegrees + 360f) % 360f
    // Slightly preserve chroma so lifted glows do not look washed out.
    val boostedSat = (hsl[1] * 1.08f).coerceIn(0f, 1f)
    val rgb = hslToRgb(shiftedHue, boostedSat, hsl[2])
    return Color(rgb[0], rgb[1], rgb[2], lifted.alpha)
}

/**
 * Generates a deterministic, harmonious same-hue surface color for books lacking a cover image.
 * The hue gently orbits around the active theme primary so the bookshelf keeps visual cohesion.
 */
fun deriveGeneratedCoverColor(
    seed: String,
    primary: Color,
    isDark: Boolean,
): Color {
    val baseHsl = rgbToHsl(primary.red, primary.green, primary.blue)
    val hash = seed.hashCode()
    // Keep hue within +-28 degrees of theme primary so fallback covers never clash.
    val hueOffset = ((hash % 57) - 28).toFloat()
    val hue = (baseHsl[0] + hueOffset + 360f) % 360f
    val saturation = if (isDark) 0.32f else 0.28f
    val lightness = if (isDark) 0.24f else 0.86f
    val rgb = hslToRgb(hue, saturation, lightness)
    return Color(rgb[0], rgb[1], rgb[2], 1f)
}

internal fun rgbToHsl(r: Float, g: Float, b: Float): FloatArray {
    val maxVal = max(r, max(g, b))
    val minVal = min(r, min(g, b))
    val delta = maxVal - minVal
    val l = (maxVal + minVal) / 2f

    val s = if (delta == 0f) {
        0f
    } else {
        delta / (1f - abs(2f * l - 1f))
    }

    val h = when {
        delta == 0f -> 0f
        maxVal == r -> 60f * (((g - b) / delta) % 6f)
        maxVal == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }

    val normalizedH = if (h < 0f) h + 360f else h
    return floatArrayOf(normalizedH, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

internal fun hslToRgb(h: Float, s: Float, l: Float): FloatArray {
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
    val m = l - c / 2f

    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }

    return floatArrayOf(
        (r1 + m).coerceIn(0f, 1f),
        (g1 + m).coerceIn(0f, 1f),
        (b1 + m).coerceIn(0f, 1f),
    )
}
