package io.legado.app.ui.book.read.page.vertical

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalLineBreakerTest {

    private val measurer = object : VerticalTextMeasurer {
        override val textSize: Float = 20f
        override val lineWidth: Float = 24f
        override val cellHeight: Float = 22f
        override fun measureRotatedAdvance(text: String): Float = 12f
        override fun resolveGlyph(raw: String, modeHint: VerticalGlyphMode?): ResolvedVerticalGlyph {
            return VerticalGlyphRules.resolveGlyph(
                raw = raw,
                modeHint = modeHint,
                supportsVert = { true },
                hasGlyph = { true },
            )
        }
    }

    @Test
    fun `tate-chu-yoko pair stays bound on the same vertical line and consumes one cell`() {
        val text = "第12章"
        val segments = VerticalTextSegmenter.segment(text)
        // Height fits 2 cells (44f): "第" (22) + "12" (22) fit on line 0; "章" wraps to line 1.
        val lines = VerticalLineBreaker.breakParagraph(
            segments = segments,
            measurer = measurer,
            availableHeight = 44f,
        )

        assertEquals(2, lines.size)
        assertEquals("第12", lines[0].text)
        assertEquals(3, lines[0].columns.size)
        assertEquals(lines[0].columns[1].startY, lines[0].columns[2].startY, 0.001f)
        assertEquals(lines[0].columns[1].endY, lines[0].columns[2].endY, 0.001f)
        assertEquals("章", lines[1].text)
    }

    @Test
    fun `kinsoku moves line-start forbidden punctuation with preceding char to next column`() {
        // 4 chars fit in 88f, but char 4 (index 4) is '。', so '字' moves with '。' to next line
        val text = "一二三四。五"
        val lines = VerticalLineBreaker.breakParagraph(
            segments = VerticalTextSegmenter.segment(text),
            measurer = measurer,
            availableHeight = 88f,
        )

        assertEquals("一二三", lines[0].text)
        assertTrue(lines[1].text.startsWith("四。"))
    }

    @Test
    fun `kinsoku prevents opening bracket at bottom of column`() {
        val text = "一二三「四"
        val lines = VerticalLineBreaker.breakParagraph(
            segments = VerticalTextSegmenter.segment(text),
            measurer = measurer,
            availableHeight = 88f,
        )

        assertEquals("一二三", lines[0].text)
        assertEquals("「四", lines[1].text)
    }

    @Test
    fun `title alignments position text top center and bottom`() {
        val segments = VerticalTextSegmenter.segment("標題")
        val top = VerticalLineBreaker.breakParagraph(segments, measurer, availableHeight = 200f, isTitle = true, titleAlignment = 0)
        val center = VerticalLineBreaker.breakParagraph(segments, measurer, availableHeight = 200f, isTitle = true, titleAlignment = 1)
        val bottom = VerticalLineBreaker.breakParagraph(segments, measurer, availableHeight = 200f, isTitle = true, titleAlignment = 3)

        assertEquals(0f, top[0].columns.first().startY, 0.001f)
        assertEquals((200f - 44f) / 2f, center[0].columns.first().startY, 0.001f)
        assertEquals(200f - 44f, bottom[0].columns.first().startY, 0.001f)
    }

    @Test
    fun `full justify distributes residual height across non-final columns`() {
        val segments = VerticalTextSegmenter.segment("一二三四五六")
        val lines = VerticalLineBreaker.breakParagraph(
            segments = segments,
            measurer = measurer,
            availableHeight = 100f, // 4 cells = 88f, residual = 12f
            fullJustify = true,
        )
        assertEquals(2, lines.size)
        assertEquals(100f, lines[0].columns.last().endY, 0.01f)
        assertEquals(0f, lines[1].columns.first().startY, 0.01f)
        assertEquals(44f, lines[1].columns.last().endY, 0.01f)
    }

    @Test
    fun `empty input and tiny height never crash or infinite loop`() {
        assertTrue(VerticalLineBreaker.breakParagraph(emptyList(), measurer, 100f).isEmpty())
        val single = VerticalLineBreaker.breakParagraph(
            VerticalTextSegmenter.segment("測試"),
            measurer = measurer,
            availableHeight = 0f,
        )
        assertEquals(2, single.size)
    }
}
