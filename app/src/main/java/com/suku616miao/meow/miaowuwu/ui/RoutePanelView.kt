package com.suku616miao.meow.miaowuwu.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import com.google.android.material.card.MaterialCardView
import com.suku616miao.meow.miaowuwu.R
import kotlin.math.abs
import kotlin.math.roundToInt

/** The card keeps its full layout. Only this bottom-aligned viewport changes height. */
class RoutePanelView(context: Context, attrs: AttributeSet) : FrameLayout(context, attrs) {
    private lateinit var card: MaterialCardView
    private lateinit var header: View
    private val edgePaint = Paint()
    var fillSpringOvershoot = UiPreferences.fillRoutePanelSpringOvershoot(context)
        set(value) {
            field = value
            invalidate()
        }
    private var expandedHeight = 0
    private var collapsedHeight = 0
    private var visibleHeight: Int? = null
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downY = 0f
    private var downHeight = 0
    var isResizing = false
        private set

    @SuppressLint("ClickableViewAccessibility") // The handle offers expand and collapse accessibility actions.
    override fun onFinishInflate() {
        super.onFinishInflate()
        card = getChildAt(0) as MaterialCardView
        header = findViewById(R.id.route_panel_header)
        findViewById<View>(R.id.route_panel_handle).apply {
            ViewCompat.replaceAccessibilityAction(this, AccessibilityActionCompat.ACTION_EXPAND, null) { _, _ ->
                resizeTo(expandedHeight)
                true
            }
            ViewCompat.replaceAccessibilityAction(this, AccessibilityActionCompat.ACTION_COLLAPSE, null) { _, _ ->
                resizeTo(collapsedHeight)
                true
            }
            setOnTouchListener { handle, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downY = event.rawY
                        downHeight = this@RoutePanelView.height
                        handle.parent.requestDisallowInterceptTouchEvent(true)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val delta = downY - event.rawY
                        if (isResizing || abs(delta) > touchSlop) {
                            isResizing = true
                            resizeTo(downHeight + delta.roundToInt())
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        isResizing = false
                        handle.parent.requestDisallowInterceptTouchEvent(false)
                    }
                    else -> return@setOnTouchListener false
                }
                true
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // The child's specs stay the same while dragging, so its measurement can be reused.
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        expandedHeight = minOf(measuredHeight, resolveSize(measuredHeight, heightMeasureSpec))
        collapsedHeight = minOf(header.measuredHeight, expandedHeight)
        val viewportHeight = heightOfPanel()
        setMeasuredDimension(measuredWidth, resolveSize(viewportHeight, heightMeasureSpec))
    }

    override fun setTranslationY(translationY: Float) {
        val previous = this.translationY
        super.setTranslationY(translationY)
        if (translationY != previous && (translationY < 0f || previous < 0f)) invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        // When the spring lifts the panel, the viewport's lower edge stays at the screen edge.
        val screenBottom = height + maxOf(0f, -translationY)
        val cardBottom = minOf(screenBottom, card.height.toFloat())
        val restore = canvas.save()
        canvas.clipRect(0f, 0f, width.toFloat(), cardBottom)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(restore)

        if (fillSpringOvershoot && cardBottom < screenBottom) {
            val colors = card.cardBackgroundColor
            edgePaint.color = colors.getColorForState(card.drawableState, colors.defaultColor)
            canvas.drawRect(0f, cardBottom, width.toFloat(), screenBottom, edgePaint)
        }
    }

    private fun heightOfPanel(): Int = (visibleHeight ?: expandedHeight).coerceIn(collapsedHeight, expandedHeight)

    private fun resizeTo(height: Int) {
        val target = height.coerceIn(collapsedHeight, expandedHeight)
        if (target == heightOfPanel()) return
        visibleHeight = if (target == expandedHeight) null else target
        requestLayout()
    }
}
