package io.legado.app.ui.book.read.page.delegate

import android.graphics.Canvas
import androidx.core.graphics.withTranslation
import io.legado.app.ui.book.read.page.ReadView
import io.legado.app.ui.book.read.page.entities.PageDirection
import io.legado.app.ui.book.read.page.vertical.VerticalPageTurnHelper

class SlidePageDelegate(readView: ReadView) : HorizontalPageDelegate(readView) {

    override fun onAnimStart(animationSpeed: Int) {
        if (isRtlPageTurn) {
            val dx = VerticalPageTurnHelper.rtlHorizontalAnimDeltaX(
                direction = mDirection,
                isCancel = isCancel,
                startX = startX,
                touchX = touchX,
                viewWidth = viewWidth,
            )
            startScroll(touchX.toInt(), 0, dx.toInt(), 0, animationSpeed)
            return
        }
        val distanceX: Float
        when (mDirection) {
            PageDirection.NEXT -> distanceX =
                if (isCancel) {
                    var dis = viewWidth - startX + touchX
                    if (dis > viewWidth) {
                        dis = viewWidth.toFloat()
                    }
                    viewWidth - dis
                } else {
                    -(touchX + (viewWidth - startX))
                }

            else -> distanceX =
                if (isCancel) {
                    -(touchX - startX)
                } else {
                    viewWidth - (touchX - startX)
                }
        }
        startScroll(touchX.toInt(), 0, distanceX.toInt(), 0, animationSpeed)
    }

    override fun onDraw(canvas: Canvas) {
        if (isRtlPageTurn) {
            onDrawRtl(canvas)
            return
        }
        val offsetX = touchX - startX

        if ((mDirection == PageDirection.NEXT && offsetX > 0)
            || (mDirection == PageDirection.PREV && offsetX < 0)
        ) return
        val distanceX = if (offsetX > 0) offsetX - viewWidth else offsetX + viewWidth
        if (!isRunning) return
        if (mDirection == PageDirection.PREV) {
            canvas.withTranslation(distanceX + viewWidth) {
                curRecorder.draw(this)
            }
            canvas.withTranslation(distanceX) {
                prevRecorder.draw(this)
            }
        } else if (mDirection == PageDirection.NEXT) {
            canvas.withTranslation(distanceX) {
                nextRecorder.draw(this)
            }
            canvas.withTranslation(distanceX - viewWidth) {
                curRecorder.draw(this)
            }
        }
    }

    private fun onDrawRtl(canvas: Canvas) {
        val offsetX = touchX - startX
        if ((mDirection == PageDirection.NEXT && offsetX < 0)
            || (mDirection == PageDirection.PREV && offsetX > 0)
        ) return
        if (!isRunning) return
        if (mDirection == PageDirection.PREV) {
            canvas.withTranslation(offsetX) {
                curRecorder.draw(this)
            }
            canvas.withTranslation(viewWidth + offsetX) {
                prevRecorder.draw(this)
            }
        } else if (mDirection == PageDirection.NEXT) {
            canvas.withTranslation(offsetX - viewWidth) {
                nextRecorder.draw(this)
            }
            canvas.withTranslation(offsetX) {
                curRecorder.draw(this)
            }
        }
    }

    override fun onAnimStop() {
        if (!isCancel) {
            readView.fillPage(mDirection)
        }
    }
}