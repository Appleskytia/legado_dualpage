package io.legado.app.ui.book.read.page.vertical

import io.legado.app.constant.PageAnim
import io.legado.app.ui.book.read.page.entities.PageDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalPageTurnHelperTest {

    @Test
    fun `scroll page anim falls back to slide or none in vertical mode`() {
        assertEquals(
            PageAnim.slidePageAnim,
            VerticalPageTurnHelper.effectivePageAnim(PageAnim.scrollPageAnim, isVertical = true, isEInkMode = false),
        )
        assertEquals(
            PageAnim.noAnim,
            VerticalPageTurnHelper.effectivePageAnim(PageAnim.scrollPageAnim, isVertical = true, isEInkMode = true),
        )
        assertEquals(
            PageAnim.simulationPageAnim,
            VerticalPageTurnHelper.effectivePageAnim(PageAnim.simulationPageAnim, isVertical = true, isEInkMode = false),
        )
        assertEquals(
            PageAnim.scrollPageAnim,
            VerticalPageTurnHelper.effectivePageAnim(PageAnim.scrollPageAnim, isVertical = false, isEInkMode = false),
        )
    }

    @Test
    fun `rtl swipe direction and cancel logic invert horizontal gestures`() {
        assertEquals(PageDirection.NEXT, VerticalPageTurnHelper.resolveSwipeDirection(deltaX = 50f, isRtl = true))
        assertEquals(PageDirection.PREV, VerticalPageTurnHelper.resolveSwipeDirection(deltaX = -50f, isRtl = true))

        assertTrue(VerticalPageTurnHelper.isSwipeCancelled(PageDirection.NEXT, focusX = 90f, lastX = 100f, isRtl = true))
        assertFalse(VerticalPageTurnHelper.isSwipeCancelled(PageDirection.NEXT, focusX = 110f, lastX = 100f, isRtl = true))

        assertTrue(VerticalPageTurnHelper.isSwipeCancelled(PageDirection.PREV, focusX = 110f, lastX = 100f, isRtl = true))
        assertFalse(VerticalPageTurnHelper.isSwipeCancelled(PageDirection.PREV, focusX = 90f, lastX = 100f, isRtl = true))
    }

    @Test
    fun `tap zones mirror left and right while preserving center top and bottom`() {
        val leftTapVertical = VerticalPageTurnHelper.resolveTapAction(
            zone = VerticalPageTurnHelper.TapZone.MID_LEFT,
            isVertical = true,
            tl = 2, tc = 2, tr = 1,
            ml = 2, mc = 0, mr = 1,
            bl = 2, bc = 1, br = 1,
        )
        val rightTapVertical = VerticalPageTurnHelper.resolveTapAction(
            zone = VerticalPageTurnHelper.TapZone.MID_RIGHT,
            isVertical = true,
            tl = 2, tc = 2, tr = 1,
            ml = 2, mc = 0, mr = 1,
            bl = 2, bc = 1, br = 1,
        )
        val centerTapVertical = VerticalPageTurnHelper.resolveTapAction(
            zone = VerticalPageTurnHelper.TapZone.MID_CENTER,
            isVertical = true,
            tl = 2, tc = 2, tr = 1,
            ml = 2, mc = 0, mr = 1,
            bl = 2, bc = 1, br = 1,
        )
        assertEquals(1, leftTapVertical)
        assertEquals(2, rightTapVertical)
        assertEquals(0, centerTapVertical)
    }

    @Test
    fun `rtl horizontal and simulation anim deltas target opposite edges`() {
        val dxNext = VerticalPageTurnHelper.rtlHorizontalAnimDeltaX(
            direction = PageDirection.NEXT,
            isCancel = false,
            startX = 100f,
            touchX = 200f,
            viewWidth = 1000,
        )
        assertEquals(900f, dxNext, 0.01f)

        val dxPrev = VerticalPageTurnHelper.rtlHorizontalAnimDeltaX(
            direction = PageDirection.PREV,
            isCancel = false,
            startX = 900f,
            touchX = 800f,
            viewWidth = 1000,
        )
        assertEquals(-900f, dxPrev, 0.01f)

        val (simDxNext, _) = VerticalPageTurnHelper.rtlSimulationAnimDelta(
            direction = PageDirection.NEXT,
            isCancel = false,
            cornerX = 0,
            cornerY = 1000,
            touchX = 200f,
            touchY = 900f,
            viewWidth = 1000,
            viewHeight = 1000,
        )
        assertEquals(1800f, simDxNext, 0.01f)
    }
}
