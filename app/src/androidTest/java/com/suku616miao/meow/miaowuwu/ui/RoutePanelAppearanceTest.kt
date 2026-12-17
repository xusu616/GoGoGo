package com.suku616miao.meow.miaowuwu.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.card.MaterialCardView
import com.suku616miao.meow.miaowuwu.MainActivity
import com.suku616miao.meow.miaowuwu.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoutePanelAppearanceTest {
    @Test
    fun springOvershootKeepsTheCroppedContentAtTheScreenEdge() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = ContextThemeWrapper(instrumentation.targetContext, R.style.AppTheme)
            val parent = FrameLayout(context).apply {
                clipChildren = false
                setBackgroundColor(Color.GREEN)
            }
            val panel = LayoutInflater.from(context).inflate(R.layout.route_panel, parent, false) as RoutePanelView
            panel.visibility = View.VISIBLE
            parent.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            val density = context.resources.displayMetrics.density
            val width = (360 * density).toInt()
            val height = (800 * density).toInt()
            fun layout() {
                parent.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                parent.layout(0, 0, width, height)
            }
            layout()
            val card = panel.getChildAt(0) as MaterialCardView
            val repeat = panel.findViewById<View>(R.id.route_repeat)
            val repeatBounds = Rect()
            repeat.getDrawingRect(repeatBounds)
            panel.offsetDescendantRectToMyCoords(repeat, repeatBounds)
            repeat.setBackgroundColor(Color.MAGENTA)
            val handle = panel.findViewById<View>(R.id.route_panel_handle)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                fun edgeColor(): Int {
                    parent.draw(canvas)
                    return bitmap.getPixel(width / 2, height - 1)
                }

                assertTrue(ViewCompat.performAccessibilityAction(handle, AccessibilityActionCompat.ACTION_COLLAPSE.id, null))
                layout()
                panel.fillSpringOvershoot = false
                panel.translationY = (panel.height - repeatBounds.centerY()).toFloat()
                assertEquals(Color.MAGENTA, edgeColor())

                panel.translationY = 0f
                assertEquals(card.cardBackgroundColor.defaultColor, edgeColor())
                assertTrue(ViewCompat.performAccessibilityAction(handle, AccessibilityActionCompat.ACTION_EXPAND.id, null))
                layout()
                panel.translationY = -12 * density
                assertEquals(Color.GREEN, edgeColor())
                panel.fillSpringOvershoot = true
                assertEquals(card.cardBackgroundColor.defaultColor, edgeColor())
            } finally {
                bitmap.recycle()
            }
        }
    }

    @Test
    fun draggingClipsOnlyTheBottomOfThePanelAndKeepsTheConfirmRowVisible() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = ContextThemeWrapper(instrumentation.targetContext, R.style.AppTheme)
            val parent = FrameLayout(context)
            val panel = LayoutInflater.from(context).inflate(R.layout.route_panel, parent, false) as RoutePanelView
            panel.visibility = View.VISIBLE
            parent.addView(panel, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
            val density = context.resources.displayMetrics.density
            val width = (360 * density).toInt()
            val height = (800 * density).toInt()
            fun layout() {
                parent.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                parent.layout(0, 0, width, height)
            }
            layout()

            val card = panel.getChildAt(0)
            val header = panel.findViewById<View>(R.id.route_panel_header)
            val handle = panel.findViewById<View>(R.id.route_panel_handle)
            val confirm = panel.findViewById<View>(R.id.route_confirm)
            val fullHeight = panel.height
            val middle = (fullHeight + header.height) / 2
            val downY = handle.height / 2f
            fun dispatch(action: Int, y: Float) {
                val now = SystemClock.uptimeMillis()
                val event = MotionEvent.obtain(now, now, action, handle.width / 2f, y, 0)
                try {
                    assertTrue(handle.dispatchTouchEvent(event))
                } finally {
                    event.recycle()
                }
            }

            dispatch(MotionEvent.ACTION_DOWN, downY)
            dispatch(MotionEvent.ACTION_MOVE, downY + fullHeight - middle)
            layout()
            assertEquals(middle, panel.height)
            dispatch(MotionEvent.ACTION_UP, downY + fullHeight - middle)
            layout()
            assertEquals(middle, panel.height)

            dispatch(MotionEvent.ACTION_DOWN, downY)
            dispatch(MotionEvent.ACTION_MOVE, downY + height)
            dispatch(MotionEvent.ACTION_UP, downY + height)
            layout()
            assertEquals(header.height, panel.height)
            assertEquals(parent.height, panel.bottom)
            assertEquals(fullHeight, card.height)
            val confirmBounds = android.graphics.Rect()
            confirm.getDrawingRect(confirmBounds)
            panel.offsetDescendantRectToMyCoords(confirm, confirmBounds)
            assertTrue(confirmBounds.bottom <= panel.height)

            dispatch(MotionEvent.ACTION_DOWN, downY)
            dispatch(MotionEvent.ACTION_MOVE, downY - height)
            dispatch(MotionEvent.ACTION_UP, downY - height)
            layout()
            assertEquals(fullHeight, panel.height)
            assertEquals(fullHeight, card.height)
        }
    }

    @Test
    fun reopeningCancelsTheClosingSpringBeforeTheNextLayout() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("routeUiSmoke") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assumeTrue(UiPreferences.springEnabled(context))
        val activity = instrumentation.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as MainActivity
        try {
            instrumentation.runOnMainSync {
                if (!activity.isRouteEditorOpen) activity.toggleRouteEditor()
            }
            instrumentation.waitForIdleSync()
            SystemClock.sleep(700)
            instrumentation.runOnMainSync {
                val panel = activity.findViewById<View>(R.id.route_panel)
                assertEquals(View.VISIBLE, panel.visibility)
                activity.toggleRouteEditor()
                val navigation = MainActivity::class.java.getDeclaredField("mNavigation")
                    .apply { isAccessible = true }.get(activity)
                val closeAnimation = AppNavigationController::class.java.getDeclaredField("buttonAnimation")
                    .apply { isAccessible = true }.get(navigation) as SpringAnimation
                assertTrue(closeAnimation.isRunning)

                // Reopen in the same frame, so the controller cannot rely on a layout callback.
                activity.toggleRouteEditor()
                assertFalse(closeAnimation.isRunning)
            }
            instrumentation.waitForIdleSync()
            SystemClock.sleep(700)
            instrumentation.runOnMainSync {
                val panel = activity.findViewById<View>(R.id.route_panel)
                assertEquals(View.VISIBLE, panel.visibility)
                assertEquals(0f, panel.translationY, 0.5f)
            }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
        }
    }

    @Test
    fun routeCardMeetsBottomEdgeWithOnlyTopCornersRounded() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = ContextThemeWrapper(instrumentation.targetContext, R.style.AppTheme)
            val parent = FrameLayout(context)
            val panel = LayoutInflater.from(context).inflate(R.layout.route_panel, parent, false) as FrameLayout
            panel.visibility = View.VISIBLE
            parent.addView(panel, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
            val density = context.resources.displayMetrics.density
            val width = (360 * density).toInt()
            val height = (800 * density).toInt()
            parent.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            parent.layout(0, 0, width, height)

            val card = panel.getChildAt(0) as MaterialCardView
            val bounds = RectF(0f, 0f, card.width.toFloat(), card.height.toFloat())
            val shape = card.shapeAppearanceModel
            assertEquals(28 * density, shape.topLeftCornerSize.getCornerSize(bounds), 0.01f)
            assertEquals(28 * density, shape.topRightCornerSize.getCornerSize(bounds), 0.01f)
            assertEquals(0f, shape.bottomLeftCornerSize.getCornerSize(bounds), 0f)
            assertEquals(0f, shape.bottomRightCornerSize.getCornerSize(bounds), 0f)
            assertEquals(0f, card.cardElevation, 0f)
            assertFalse(card.useCompatPadding)
            assertEquals(0, card.left)
            assertEquals(0, card.top)
            assertEquals(panel.width, card.right)
            assertEquals(panel.height, card.bottom)
            assertEquals(parent.height, panel.bottom)
            val background = panel.background
            assertTrue(background == null ||
                background is ColorDrawable && Color.alpha(background.color) == 0)
        }
    }
}
