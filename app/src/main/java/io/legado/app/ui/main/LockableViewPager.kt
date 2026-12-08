package io.legado.app.ui.main

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import androidx.viewpager.widget.ViewPager

/**
 * ViewPager whose horizontal swipe can be locked on demand.
 *
 * Used by `BookshelfFragment3` (`legado-thumb-first-spec` Section 4) so the main
 * bookshelf stays strictly vertical-scroll and leaves horizontal gestures solely
 * for per-card left-swipe actions, without breaking legacy style1/style2 behavior.
 */
class LockableViewPager @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : ViewPager(context, attrs) {

    var swipeEnabled: Boolean = true

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        return swipeEnabled && super.onInterceptTouchEvent(ev)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        return swipeEnabled && super.onTouchEvent(ev)
    }
}
