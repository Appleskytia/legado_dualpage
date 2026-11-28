package io.legado.app.ui.book.read.page.vertical

import io.legado.app.constant.PageAnim
import io.legado.app.ui.book.read.page.entities.PageDirection
import kotlin.math.abs

/**
 * 直排模式 RTL（右翻左）翻頁與動畫幾何計算器（純函式）。
 */
object VerticalPageTurnHelper {

    /**
     * 直排開啟時不支援上下捲動翻頁，執行期退避為水平滑動（墨水屏退避為無動畫），
     * 不覆寫使用者原本儲存的設定值。
     */
    fun effectivePageAnim(
        configuredAnim: Int,
        isVertical: Boolean,
        isEInkMode: Boolean,
    ): Int {
        if (!isVertical) return configuredAnim
        if (configuredAnim == PageAnim.scrollPageAnim) {
            return if (isEInkMode) PageAnim.noAnim else PageAnim.slidePageAnim
        }
        return configuredAnim
    }

    /**
     * 根據橫／直排決定水平滑動方向對應的翻頁語意。
     */
    fun resolveSwipeDirection(deltaX: Float, isRtl: Boolean): PageDirection {
        return if (isRtl) {
            if (deltaX > 0f) PageDirection.NEXT else PageDirection.PREV
        } else {
            if (deltaX > 0f) PageDirection.PREV else PageDirection.NEXT
        }
    }

    /**
     * 判斷手勢中途往反方向回拉時是否取消本次翻頁。
     */
    fun isSwipeCancelled(
        direction: PageDirection,
        focusX: Float,
        lastX: Float,
        isRtl: Boolean,
    ): Boolean {
        return if (isRtl) {
            when (direction) {
                PageDirection.NEXT -> focusX < lastX
                PageDirection.PREV -> focusX > lastX
                else -> false
            }
        } else {
            when (direction) {
                PageDirection.NEXT -> focusX > lastX
                PageDirection.PREV -> focusX < lastX
                else -> false
            }
        }
    }

    /**
     * 直排模式下計算覆蓋/滑動翻頁動畫的水平滾動距離 dx。
     */
    fun rtlHorizontalAnimDeltaX(
        direction: PageDirection,
        isCancel: Boolean,
        startX: Float,
        touchX: Float,
        viewWidth: Int,
    ): Float {
        val w = viewWidth.toFloat()
        return when (direction) {
            PageDirection.NEXT -> if (isCancel) {
                -(touchX - startX).coerceIn(0f, w)
            } else {
                w - (touchX - startX)
            }

            PageDirection.PREV -> if (isCancel) {
                -(touchX - startX)
            } else {
                -(w + (touchX - startX))
            }

            else -> 0f
        }
    }

    /**
     * 仿真翻頁在直排 RTL 模式下計算滾動位移 (dx, dy)。
     */
    fun rtlSimulationAnimDelta(
        direction: PageDirection,
        isCancel: Boolean,
        cornerX: Int,
        cornerY: Int,
        touchX: Float,
        touchY: Float,
        viewWidth: Int,
        viewHeight: Int,
    ): Pair<Float, Float> {
        val dx = if (isCancel) {
            if (direction == PageDirection.NEXT) {
                if (cornerX == 0) -touchX else viewWidth - touchX
            } else {
                viewWidth * 2f - touchX
            }
        } else {
            if (direction == PageDirection.NEXT) {
                viewWidth * 2f - touchX
            } else {
                -touchX
            }
        }
        val dy = if (cornerY > 0) {
            viewHeight - touchY
        } else if (isCancel) {
            -touchY
        } else {
            1f - touchY
        }
        return dx to dy
    }

    /**
     * 直排點擊九宮格映射：左右兩側鏡像對換，上下中欄與正中選單保持原動作。
     */
    enum class TapZone {
        TOP_LEFT, TOP_CENTER, TOP_RIGHT,
        MID_LEFT, MID_CENTER, MID_RIGHT,
        BOT_LEFT, BOT_CENTER, BOT_RIGHT,
    }

    fun resolveTapAction(
        zone: TapZone,
        isVertical: Boolean,
        tl: Int, tc: Int, tr: Int,
        ml: Int, mc: Int, mr: Int,
        bl: Int, bc: Int, br: Int,
    ): Int {
        if (!isVertical) {
            return when (zone) {
                TapZone.TOP_LEFT -> tl
                TapZone.TOP_CENTER -> tc
                TapZone.TOP_RIGHT -> tr
                TapZone.MID_LEFT -> ml
                TapZone.MID_CENTER -> mc
                TapZone.MID_RIGHT -> mr
                TapZone.BOT_LEFT -> bl
                TapZone.BOT_CENTER -> bc
                TapZone.BOT_RIGHT -> br
            }
        }
        return when (zone) {
            TapZone.TOP_LEFT -> tr
            TapZone.TOP_CENTER -> tc
            TapZone.TOP_RIGHT -> tl
            TapZone.MID_LEFT -> mr
            TapZone.MID_CENTER -> mc
            TapZone.MID_RIGHT -> ml
            TapZone.BOT_LEFT -> br
            TapZone.BOT_CENTER -> bc
            TapZone.BOT_RIGHT -> bl
        }
    }

    fun rtlSwipeStartPointX(direction: PageDirection, viewWidth: Int): Float {
        return when (direction) {
            PageDirection.NEXT -> viewWidth.toFloat() * 0.1f
            PageDirection.PREV -> viewWidth.toFloat()
            else -> 0f
        }
    }

    fun clampHorizontalOffset(offsetX: Float, direction: PageDirection, viewWidth: Int): Float {
        val w = viewWidth.toFloat()
        return when (direction) {
            PageDirection.NEXT -> offsetX.coerceIn(0f, w)
            PageDirection.PREV -> offsetX.coerceIn(-w, 0f)
            else -> 0f
        }
    }

    fun simulationCornerX(direction: PageDirection, startX: Float, viewWidth: Int): Float {
        return when (direction) {
            PageDirection.NEXT, PageDirection.PREV -> 0f
            else -> abs(startX).coerceAtMost(viewWidth.toFloat())
        }
    }
}
