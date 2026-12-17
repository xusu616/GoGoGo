package com.suku616miao.meow.miaowuwu.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SidebarSpringEdgeTest {
    @Test
    fun extensionMatchesVisibleHeaderAndCoversOnlyTheJoinedEdge() {
        val bitmap = Bitmap.createBitmap(10, 12, Bitmap.Config.ARGB_8888)
        try {
            val edge = SidebarSpringEdge().apply {
                setBounds(0, 2, 4, 10)
                setColors(Color.WHITE, SidebarSpringEdge.Header(0, 6, Color.CYAN))
                alpha = 255
            }
            // The former inner shadow is underneath the strip; the outer shadow is outside it.
            bitmap.eraseColor(Color.DKGRAY)
            edge.draw(Canvas(bitmap))
            assertEquals(Color.DKGRAY, bitmap.getPixel(1, 1))
            assertEquals(Color.CYAN, bitmap.getPixel(3, 2))
            assertEquals(Color.CYAN, bitmap.getPixel(3, 5))
            assertEquals(Color.WHITE, bitmap.getPixel(3, 6))
            assertEquals(Color.DKGRAY, bitmap.getPixel(4, 6))

            bitmap.eraseColor(Color.TRANSPARENT)
            edge.alpha = 128
            edge.draw(Canvas(bitmap))
            assertEquals(128, Color.alpha(bitmap.getPixel(3, 5)))
            assertEquals(128, Color.alpha(bitmap.getPixel(3, 6)))
        } finally {
            bitmap.recycle()
        }
    }
}
