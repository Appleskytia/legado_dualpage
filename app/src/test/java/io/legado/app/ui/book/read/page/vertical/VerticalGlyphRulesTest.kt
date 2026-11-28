package io.legado.app.ui.book.read.page.vertical

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalGlyphRulesTest {

    @Test
    fun `openType vert is preferred when supported by font`() {
        val resolved = VerticalGlyphRules.resolveGlyph(
            raw = "「",
            supportsVert = { it == "「" },
            hasGlyph = { true },
        )
        assertEquals("「", resolved.displayText)
        assertEquals(VerticalGlyphMode.UPRIGHT, resolved.mode)
    }

    @Test
    fun `falls back to unicode vertical form when vert is unavailable and glyph exists`() {
        val resolved = VerticalGlyphRules.resolveGlyph(
            raw = "「",
            supportsVert = { false },
            hasGlyph = { it == "\uFE41" },
        )
        assertEquals("\uFE41", resolved.displayText)
        assertEquals(VerticalGlyphMode.PUNCTUATION_VERTICAL, resolved.mode)

        val dash = VerticalGlyphRules.resolveGlyph(
            raw = "—",
            supportsVert = { false },
            hasGlyph = { it == "\uFE31" },
        )
        assertEquals("\uFE31", dash.displayText)
        assertEquals(VerticalGlyphMode.PUNCTUATION_VERTICAL, dash.mode)
    }

    @Test
    fun `rotates bracket 90 deg when neither vert nor unicode presentation glyph exists`() {
        val resolved = VerticalGlyphRules.resolveGlyph(
            raw = "《",
            supportsVert = { false },
            hasGlyph = { false },
        )
        assertEquals("《", resolved.displayText)
        assertEquals(VerticalGlyphMode.ROTATED_90_CW, resolved.mode)
    }

    @Test
    fun `corner punctuation degrades gracefully without producing missing glyph`() {
        val withVert = VerticalGlyphRules.resolveGlyph("。", supportsVert = { true }, hasGlyph = { false })
        assertEquals(VerticalGlyphMode.UPRIGHT, withVert.mode)

        val withUnicode = VerticalGlyphRules.resolveGlyph("。", supportsVert = { false }, hasGlyph = { it == "\uFE12" })
        assertEquals("\uFE12", withUnicode.displayText)
        assertEquals(VerticalGlyphMode.PUNCTUATION_VERTICAL, withUnicode.mode)

        val plainFallback = VerticalGlyphRules.resolveGlyph("。", supportsVert = { false }, hasGlyph = { false })
        assertEquals("。", plainFallback.displayText)
        assertEquals(VerticalGlyphMode.UPRIGHT, plainFallback.mode)
    }

    @Test
    fun `latin letters and cjk ideographs get expected orientations`() {
        val latin = VerticalGlyphRules.resolveGlyph("A", supportsVert = { true }, hasGlyph = { true })
        assertEquals(VerticalGlyphMode.ROTATED_90_CW, latin.mode)

        val cjk = VerticalGlyphRules.resolveGlyph("漢", supportsVert = { true }, hasGlyph = { true })
        assertEquals(VerticalGlyphMode.UPRIGHT, cjk.mode)
    }

    @Test
    fun `kinsoku forbidden sets classify closing and opening punctuation`() {
        assertTrue(VerticalGlyphRules.isLineStartForbidden("。"))
        assertTrue(VerticalGlyphRules.isLineStartForbidden("」"))
        assertFalse(VerticalGlyphRules.isLineStartForbidden("「"))

        assertTrue(VerticalGlyphRules.isLineEndForbidden("「"))
        assertTrue(VerticalGlyphRules.isLineEndForbidden("（"))
        assertFalse(VerticalGlyphRules.isLineEndForbidden("」"))
    }
}
