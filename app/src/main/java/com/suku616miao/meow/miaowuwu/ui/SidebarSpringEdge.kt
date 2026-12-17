package com.suku616miao.meow.miaowuwu.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/** Paints the exposed strip, with a separate color for the visible part of the drawer header. */
internal class SidebarSpringEdge : Drawable() {
    data class Header(val top: Int, val bottom: Int, val color: Int)

    private val paint = Paint()
    private var bodyColor = Color.TRANSPARENT
    private var header: Header? = null
    private var opacity = 0

    fun setColors(body: Int, header: Header?) {
        bodyColor = body
        this.header = header
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        if (opacity == 0 || bounds.isEmpty) return
        val header = header
        if (header == null) {
            drawSection(canvas, bounds.top, bounds.bottom, bodyColor)
            return
        }
        val headerTop = header.top.coerceIn(bounds.top, bounds.bottom)
        val headerBottom = header.bottom.coerceIn(headerTop, bounds.bottom)
        drawSection(canvas, bounds.top, headerTop, bodyColor)
        drawSection(canvas, headerTop, headerBottom, header.color)
        drawSection(canvas, headerBottom, bounds.bottom, bodyColor)
    }

    private fun drawSection(canvas: Canvas, top: Int, bottom: Int, color: Int) {
        paint.color = color
        paint.alpha = (Color.alpha(color) * opacity + 127) / 255
        canvas.drawRect(bounds.left.toFloat(), top.toFloat(), bounds.right.toFloat(), bottom.toFloat(), paint)
    }

    override fun setAlpha(alpha: Int) {
        if (opacity == alpha) return
        opacity = alpha
        invalidateSelf()
    }

    override fun getAlpha(): Int = opacity

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
