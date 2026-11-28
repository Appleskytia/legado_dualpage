package io.legado.app.ui.book.read.page.vertical

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalTextSegmenterTest {

    @Test
    fun `two digit standalone numbers use paired tate-chu-yoko while keeping 1-to-1 char offsets`() {
        val input = "第12章共3天"
        val segments = VerticalTextSegmenter.segment(input)

        assertEquals(input.length, segments.sumOf { it.rawText.length })
        assertEquals("第", segments[0].rawText)
        assertEquals(null, segments[0].modeHint)

        assertEquals("1", segments[1].rawText)
        assertEquals(VerticalGlyphMode.TATE_CHU_YOKO, segments[1].modeHint)
        assertEquals(0, segments[1].tateChuYokoIndex)
        assertEquals(2, segments[1].tateChuYokoCount)

        assertEquals("2", segments[2].rawText)
        assertEquals(VerticalGlyphMode.TATE_CHU_YOKO, segments[2].modeHint)
        assertEquals(1, segments[2].tateChuYokoIndex)
        assertEquals(2, segments[2].tateChuYokoCount)

        assertEquals("3", segments[5].rawText)
        assertEquals(VerticalGlyphMode.TATE_CHU_YOKO, segments[5].modeHint)
        assertEquals(1, segments[5].tateChuYokoCount)
    }

    @Test
    fun `three or more digits and latin-adjacent or decimal digits rotate 90 degrees`() {
        for (sample in listOf("2026年", "v2版", "MP3", "12.5kg")) {
            val segments = VerticalTextSegmenter.segment(sample)
            assertEquals(sample.length, segments.sumOf { it.rawText.length })
            segments.filter { it.rawText.all { ch -> ch in '0'..'9' } }.forEach { seg ->
                assertEquals(
                    "Expected rotated digit in '$sample', got ${seg.modeHint}",
                    VerticalGlyphMode.ROTATED_90_CW,
                    seg.modeHint,
                )
            }
        }
    }

    @Test
    fun `surrogate pairs and combining marks stay intact without losing length`() {
        val input = "　　𠮷野家e\u0301😀"
        val segments = VerticalTextSegmenter.segment(input, indentLength = 2)

        assertEquals(input.length, segments.sumOf { it.rawText.length })
        assertEquals(VerticalSegmentKind.INDENT, segments[0].kind)
        assertEquals(VerticalSegmentKind.INDENT, segments[1].kind)
        assertEquals("𠮷", segments[2].rawText)
        assertEquals("e\u0301", segments[5].rawText)
        assertEquals("😀", segments[6].rawText)
    }

    @Test
    fun `image and review placeholders are tagged cleanly`() {
        val input = "圖\u7962文\uA9C1"
        val segments = VerticalTextSegmenter.segment(
            input,
            imagePlaceholderChar = '\u7962',
            reviewPlaceholderChar = '\uA9C1',
        )
        assertEquals(4, segments.size)
        assertEquals(VerticalSegmentKind.IMAGE_PLACEHOLDER, segments[1].kind)
        assertEquals(VerticalSegmentKind.REVIEW_PLACEHOLDER, segments[3].kind)
        assertTrue(segments.sumOf { it.rawText.length } == input.length)
    }
}
