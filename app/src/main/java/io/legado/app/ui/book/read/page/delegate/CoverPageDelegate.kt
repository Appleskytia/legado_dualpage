package io.legado.app.ui.book.read.page.delegate

import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import io.legado.app.ui.book.read.page.ReadView
import io.legado.app.ui.book.read.page.entities.PageDirection
import io.legado.app.ui.book.read.page.vertical.VerticalPageTurnHelper
import io.legado.app.utils.screenshot

class CoverPageDelegate(readView: ReadView) : HorizontalPageDelegate(readView) {
    private val shadowDrawableR: GradientDrawable
    private val shadowDrawableL: GradientDrawable

    init {
        val shadowColors = intArrayOf(0x66111111, 0x00000000)
        shadowDrawableR = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT, shadowColors
        )
        shadowDrawableR.gradientType = GradientDrawable.LINEAR_GRADIENT
        shadowDrawableL = GradientDrawable(
            GradientDrawable.Orientation.RIGHT_LEFT, shadowColors
        )
        shadowDrawableL.gradientType = GradientDrawable.LINEAR_GRADIENT
    }

    override fun onDraw(canvas: Canvas) {
        if (!isRunning) return
        if (isRtlPageTurn) {
            onDrawRtl(canvas)
            return
        }
        val offsetX = touchX - startX

        if ((mDirection == PageDirection.NEXT && offsetX > 0)
            || (mDirection == PageDirection.PREV && offsetX < 0)
        ) {
            return
        }

        val distanceX = if (offsetX > 0) offsetX - viewWidth else offsetX + viewWidth
        if (mDirection == PageDirection.PREV) {
            if (offsetX <= viewWidth) {
                canvas.withTranslation(distanceX) {
                    prevRecorder.draw(canvas)
                }
                addShadow(distanceX, canvas)
            } else {
                prevRecorder.draw(canvas)
            }
        } else if (mDirection == PageDirection.NEXT) {
            val width = nextRecorder.width.toFloat()
            val height = nextRecorder.height.toFloat()
            canvas.withClip(width + offsetX, 0f, width, height) {
                nextRecorder.draw(this)
            }
            canvas.withTranslation(distanceX - viewWidth) {
                curRecorder.draw(this)
            }
            addShadow(distanceX, canvas)
        }
    }

    private fun onDrawRtl(canvas: Canvas) {
        val offsetX = touchX - startX
        if ((mDirection == PageDirection.NEXT && offsetX < 0)
            || (mDirection == PageDirection.PREV && offsetX > 0)
        ) {
            return
        }
        if (mDirection == PageDirection.PREV) {
            val distanceX = viewWidth + offsetX
            if (-offsetX <= viewWidth) {
                canvas.withTranslation(distanceX) {
                    prevRecorder.draw(canvas)
                }
                addShadowLeft(distanceX, canvas)
            } else {
                prevRecorder.draw(canvas)
            }
        } else if (mDirection == PageDirection.NEXT) {
            val width = nextRecorder.width.toFloat()
            val height = nextRecorder.height.toFloat()
            canvas.withClip(0f, 0f, offsetX.coerceAtMost(width), height) {
                nextRecorder.draw(this)
            }
            canvas.withTranslation(offsetX) {
                curRecorder.draw(this)
            }
            if (offsetX > 0f && offsetX < viewWidth) {
                addShadowLeft(offsetX, canvas)
            }
        }
    }

    override fun setBitmap() {
        when (mDirection) {
            PageDirection.PREV -> {
                prevPage.screenshot(prevRecorder)
            }

            PageDirection.NEXT -> {
                nextPage.screenshot(nextRecorder)
                curPage.screenshot(curRecorder)
            }

            else -> Unit
        }
    }

    private fun addShadow(left: Float, canvas: Canvas) {
        if (left == 0f) return
        val dx = if (left < 0) {
            left + viewWidth
        } else {
            left
        }
        canvas.withTranslation(dx) {
            shadowDrawableR.draw(canvas)
        }
    }

    private fun addShadowLeft(rightEdge: Float, canvas: Canvas) {
        if (rightEdge <= 0f || rightEdge >= viewWidth) return
        canvas.withTranslation(rightEdge - 30f) {
            shadowDrawableL.draw(canvas)
        }
    }

    override fun setViewSize(width: Int, height: Int) {
        super.setViewSize(width, height)
        shadowDrawableR.setBounds(0, 0, 30, viewHeight)
        shadowDrawableL.setBounds(0, 0, 30, viewHeight)
    }

    override fun onAnimStop() {
        if (!isCancel) {
            readView.fillPage(mDirection)
        }
    }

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

}
