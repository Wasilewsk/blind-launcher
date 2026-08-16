package com.blindlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.math.abs

private const val ACTION_NEXT_PAGE = 0x10000001
private const val ACTION_PREVIOUS_PAGE = 0x10000002

/**
 * The "pages section" at the bottom of Home.
 *
 * It shows "Page X / Y". For sighted / non-TalkBack users, swiping down goes to
 * the next page and swiping up goes back.
 *
 * For TalkBack users (who own the one-finger swipe gesture), it exposes:
 *  - "Next page" / "Previous page" in the Actions menu, and
 *  - two-finger swipe up/down (TalkBack's universal scroll gesture), mapped via
 *    the standard scroll-forward / scroll-backward accessibility actions.
 */
class PagerStripView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onNextPage: (() -> Unit)? = null
    var onPreviousPage: (() -> Unit)? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFECEFF1.toInt()
        textSize = 20f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.CENTER
    }
    private val swipeThresholdPx = 24f * resources.displayMetrics.density

    private var currentPage = 0
    private var pageCount = 0
    private var downY = 0f

    fun setPage(current: Int, count: Int) {
        currentPage = current
        pageCount = count
        contentDescription = description()
        invalidate()
    }

    private fun description(): String = context.getString(
        R.string.page_switcher_description, currentPage + 1, pageCount
    )

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (pageCount <= 0) return
        val text = context.getString(R.string.page_of, currentPage + 1, pageCount)
        val x = width / 2f
        val y = height / 2f - (paint.ascent() + paint.descent()) / 2f
        canvas.drawText(text, x, y, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val delta = event.y - downY
                if (abs(delta) > swipeThresholdPx) {
                    if (delta > 0) {
                        onNextPage?.invoke()
                    } else {
                        onPreviousPage?.invoke()
                    }
                } else {
                    // A plain tap simply announces the current position.
                    performClick()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        announceCurrentPage()
        return true
    }

    private fun announceCurrentPage() {
        if (pageCount <= 0) return
        announceForAccessibility(
            context.getString(R.string.page_announcement, currentPage + 1, pageCount)
        )
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = PagerStripView::class.java.name
        info.contentDescription = description()
        info.isClickable = true
        info.isScrollable = true
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
        info.addAction(
            AccessibilityNodeInfo.AccessibilityAction(
                ACTION_NEXT_PAGE, context.getString(R.string.action_next_page)
            )
        )
        info.addAction(
            AccessibilityNodeInfo.AccessibilityAction(
                ACTION_PREVIOUS_PAGE, context.getString(R.string.action_previous_page)
            )
        )
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        return when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, ACTION_NEXT_PAGE -> {
                onNextPage?.invoke()
                sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SCROLLED)
                true
            }
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, ACTION_PREVIOUS_PAGE -> {
                onPreviousPage?.invoke()
                sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SCROLLED)
                true
            }
            else -> super.performAccessibilityAction(action, arguments)
        }
    }
}
