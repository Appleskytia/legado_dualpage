package io.legado.app.ui.book.read.page.vertical

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VerticalTouchHandlerTest {

    private val col0 = VerticalTouchHandler.VerticalLineHitBox(
        left = 860f,
        right = 900f,
        centerX = 880f,
        top = 50f,
        bottom = 250f,
        isRightHalfLine = true,
        columns = listOf(
            VerticalTouchHandler.VerticalColumnHitBox(50f, 100f),
            VerticalTouchHandler.VerticalColumnHitBox(100f, 150f, isTateChuYokoPairFirst = true),
            VerticalTouchHandler.VerticalColumnHitBox(100f, 150f, isTateChuYokoPairSecond = true),
            VerticalTouchHandler.VerticalColumnHitBox(150f, 200f),
            VerticalTouchHandler.VerticalColumnHitBox(200f, 250f, isReview = true, reviewCount = 3),
        ),
    )

    private val colLeftHalf = VerticalTouchHandler.VerticalLineHitBox(
        left = 360f,
        right = 400f,
        centerX = 380f,
        top = 50f,
        bottom = 200f,
        isRightHalfLine = false,
        columns = listOf(
            VerticalTouchHandler.VerticalColumnHitBox(50f, 100f),
            VerticalTouchHandler.VerticalColumnHitBox(100f, 150f),
        ),
    )

    @Test
    fun `exact hit distinguishes tate-chu-yoko left and right digits and review icon`() {
        val hitFirst = VerticalTouchHandler.hitTestExact(listOf(col0), x = 870f, y = 120f)
        assertNotNull(hitFirst)
        assertEquals(1, hitFirst!!.columnIndex)

        val hitSecond = VerticalTouchHandler.hitTestExact(listOf(col0), x = 890f, y = 120f)
        assertNotNull(hitSecond)
        assertEquals(2, hitSecond!!.columnIndex)

        val hitReview = VerticalTouchHandler.hitTestExact(listOf(col0), x = 880f, y = 225f)
        assertNotNull(hitReview)
        assertEquals(4, hitReview!!.columnIndex)

        assertNull(VerticalTouchHandler.hitTestExact(listOf(col0), x = 700f, y = 120f))
    }

    @Test
    fun `rough hit isolates dual page halves and snaps boundary positions`() {
        val lines = listOf(col0, colLeftHalf)

        val rightTop = VerticalTouchHandler.hitTestRough(
            lines = lines,
            doublePage = true,
            viewWidth = 1000,
            x = 820f,
            y = 10f,
        )
        assertEquals(VerticalTouchHandler.VerticalHitResult(0, -1), rightTop)

        val leftBottom = VerticalTouchHandler.hitTestRough(
            lines = lines,
            doublePage = true,
            viewWidth = 1000,
            x = 450f,
            y = 400f,
        )
        assertEquals(VerticalTouchHandler.VerticalHitResult(1, 2), leftBottom)
    }

    @Test
    fun `cursor anchors align to left-top for start and right-bottom for end`() {
        val start = VerticalTouchHandler.startCursorAnchorCoords(
            lineLeft = 860f,
            startY = 100f,
            endY = 150f,
            charIndex = 1,
            columnCount = 4,
            relativeOffset = 0f,
        )
        assertEquals(860f, start.x, 0f)
        assertEquals(100f, start.y, 0f)

        val end = VerticalTouchHandler.endCursorAnchorCoords(
            lineRight = 900f,
            startY = 100f,
            endY = 150f,
            charIndex = 1,
            relativeOffset = 0f,
        )
        assertEquals(900f, end.x, 0f)
        assertEquals(150f, end.y, 0f)
    }
}
