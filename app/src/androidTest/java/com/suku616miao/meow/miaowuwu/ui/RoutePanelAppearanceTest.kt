package com.suku616miao.meow.miaowuwu.ui

import android.graphics.Color
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.card.MaterialCardView
import com.suku616miao.meow.miaowuwu.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoutePanelAppearanceTest {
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
