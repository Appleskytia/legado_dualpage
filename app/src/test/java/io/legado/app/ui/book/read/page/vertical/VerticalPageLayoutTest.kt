package io.legado.app.ui.book.read.page.vertical

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalPageLayoutTest {

    private fun baseMetrics(doublePage: Boolean = false, textBottomJustify: Boolean = false) =
        VerticalLayoutMetrics(
            viewWidth = if (doublePage) 1000 else 500,
            viewHeight = 800,
            paddingLeft = 20,
            paddingTop = 20,
            paddingRight = 20,
            paddingBottom = 20,
            doublePage = doublePage,
            lineSpacingExtra = 1.2f,
            titleLineSpacingExtra = 1.0f,
            paragraphSpacing = 0,
            titleTopSpacing = 0,
            titleBottomSpacing = 0,
            titleNumberSpacing = 0,
            textBottomJustify = textBottomJustify,
            textFullJustify = true,
            paragraphIndent = "　　",
            titleMode = 0,
        )

    @Test
    fun `single page places columns strictly from right to left`() {
        val pages = VerticalPageFlowGeometry.simulateFlow(
            columnCountsPerParagraph = listOf(4),
            lineWidth = 40f,
            lineSpacing = 1.2f,
            paragraphSpacing = 0,
            metrics = baseMetrics(doublePage = false),
        )
        assertEquals(1, pages.size)
        val lines = pages[0].lines
        assertEquals(4, lines.size)
        assertEquals(480f, lines[0].lineRight, 0.01f)
        for (i in 1 until lines.size) {
            assertTrue(lines[i].lineRight < lines[i - 1].lineLeft)
            assertTrue(lines[i].lineLeft >= 20f)
        }
    }

    @Test
    fun `dual page fills right half right-to-left then left half right-to-left`() {
        // Each half has width = 500 - 20 - 20 = 460f.
        // With lineWidth=40f, stepX=48f: fits 9 columns (last leftEdge = 980 - 8*48 - 40 = 556 >= 520; 10th would be 508 < 520).
        val pages = VerticalPageFlowGeometry.simulateFlow(
            columnCountsPerParagraph = listOf(20),
            lineWidth = 40f,
            lineSpacing = 1.2f,
            paragraphSpacing = 0,
            metrics = baseMetrics(doublePage = true),
        )
        assertEquals(2, pages.size)
        val firstPage = pages[0]
        assertEquals(9, firstPage.rightHalfLineCount)
        assertEquals(18, firstPage.lines.size)

        val rightHalf = firstPage.lines.subList(0, firstPage.rightHalfLineCount)
        val leftHalf = firstPage.lines.subList(firstPage.rightHalfLineCount, firstPage.lines.size)

        // Right half stays within [520, 980] and descends right->left
        assertEquals(980f, rightHalf.first().lineRight, 0.01f)
        assertTrue(rightHalf.all { it.isRightHalfLine && it.lineLeft >= 520f })
        for (i in 1 until rightHalf.size) {
            assertTrue(rightHalf[i].lineCenterX < rightHalf[i - 1].lineCenterX)
        }

        // Left half stays within [20, 480] and descends right->left
        assertEquals(480f, leftHalf.first().lineRight, 0.01f)
        assertTrue(leftHalf.all { !it.isRightHalfLine && it.lineLeft >= 20f && it.lineRight <= 480f })
        for (i in 1 until leftHalf.size) {
            assertTrue(leftHalf[i].lineCenterX < leftHalf[i - 1].lineCenterX)
        }

        // Binding gap between rightHalf leftmost and leftHalf rightmost
        assertTrue(rightHalf.last().lineLeft - leftHalf.first().lineRight >= 40f)
        assertEquals(2, pages[1].lines.size)
    }

    @Test
    fun `horizontal justification aligns full half-page flush to left edge`() {
        val pages = VerticalPageFlowGeometry.simulateFlow(
            columnCountsPerParagraph = listOf(10),
            lineWidth = 40f,
            lineSpacing = 1.2f,
            paragraphSpacing = 0,
            metrics = baseMetrics(doublePage = false, textBottomJustify = true),
        )
        val firstPage = pages[0]
        assertEquals(480f, firstPage.lines.first().lineRight, 0.01f)
        assertEquals(20f, firstPage.lines.last().lineLeft, 0.01f)
    }

    @Test
    fun `negative line spacing never reverses column direction`() {
        val step = VerticalPageFlowGeometry.columnStepX(lineWidth = 40f, lineSpacing = -1.0f)
        assertTrue(step >= 28f)
    }

    @Test
    fun `invalid viewport dimensions do not crash or loop`() {
        val empty = VerticalPageFlowGeometry.simulateFlow(
            columnCountsPerParagraph = listOf(5),
            lineWidth = 40f,
            lineSpacing = 1.2f,
            paragraphSpacing = 2,
            metrics = baseMetrics().copy(viewWidth = 0),
        )
        assertTrue(empty.isEmpty())
    }

    @Test
    fun `image dimensions scale proportionally within half page bounds`() {
        val (w, h) = VerticalPageFlowGeometry.fitImageDimensions(
            srcWidth = 1000,
            srcHeight = 500,
            availW = 400f,
            availH = 700f,
            fillWidth = false,
        )
        assertEquals(400f, w, 0.01f)
        assertEquals(200f, h, 0.01f)

        val (wTall, hTall) = VerticalPageFlowGeometry.fitImageDimensions(
            srcWidth = 500,
            srcHeight = 2000,
            availW = 400f,
            availH = 600f,
            fillWidth = true,
        )
        assertEquals(150f, wTall, 0.01f)
        assertEquals(600f, hTall, 0.01f)
        assertFalse(wTall > 400f)
    }
}
