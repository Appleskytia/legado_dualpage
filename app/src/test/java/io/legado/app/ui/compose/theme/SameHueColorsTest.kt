package io.legado.app.ui.compose.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SameHueColorsTest {

    @Test
    fun deriveHueShiftedGlow_liftsLuminanceAndShiftsHue() {
        val base = Color(0xFF3E5AA9)
        val glow = deriveHueShiftedGlow(base, liftFraction = 0.38f, hueShiftDegrees = 10f)

        val baseHsl = rgbToHsl(base.red, base.green, base.blue)
        val glowHsl = rgbToHsl(glow.red, glow.green, glow.blue)

        assertTrue("Glow should be brighter than base primary", glowHsl[2] > baseHsl[2])
        assertNotEquals("Glow hue should shift away from raw base hue", baseHsl[0], glowHsl[0], 1f)
    }

    @Test
    fun deriveGeneratedCoverColor_isDeterministicAndDistinctForDifferentTitles() {
        val primary = Color(0xFF3E5AA9)
        val c1 = deriveGeneratedCoverColor("詭秘之主", primary, isDark = false)
        val c2 = deriveGeneratedCoverColor("詭秘之主", primary, isDark = false)
        val c3 = deriveGeneratedCoverColor("道詭異仙", primary, isDark = false)

        assertEquals(c1, c2)
        assertNotEquals(c1, c3)
    }

    @Test
    fun deriveSameHueColors_producesDarkerConfirmColorThanContainer() {
        val primary = Color(0xFF3E5AA9)
        val container = Color(0xFFDBE1FF)
        val derived = deriveSameHueColors(
            primary = primary,
            primaryContainer = container,
            outlineVariant = Color(0xFFC5C6D0),
            isDark = false,
        )

        val containerHsl = rgbToHsl(container.red, container.green, container.blue)
        val confirmHsl = rgbToHsl(
            derived.deepConfirm.red,
            derived.deepConfirm.green,
            derived.deepConfirm.blue,
        )

        assertTrue("Deep confirm should be darker than primaryContainer", confirmHsl[2] < containerHsl[2])
    }
}
