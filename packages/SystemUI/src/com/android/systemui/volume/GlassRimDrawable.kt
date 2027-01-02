/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable

/**
 * The light edge of a glass surface in HyperOS, [width] pixels wide. It is brighter at the upper
 * and the lower edge than at the sides.
 */
internal class GlassRimDrawable(private val width: Float) : Drawable() {
    private val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width
        }

    var cornerRadius = 0f
        set(value) {
            field = value
            invalidateSelf()
        }

    override fun onBoundsChange(bounds: Rect) {
        paint.shader =
            LinearGradient(
                0f,
                bounds.top.toFloat(),
                0f,
                bounds.bottom.toFloat(),
                Colors,
                Stops,
                Shader.TileMode.CLAMP,
            )
    }

    override fun draw(canvas: Canvas) {
        val half = width / 2
        val radius = (cornerRadius - half).coerceAtLeast(0f)
        canvas.drawRoundRect(
            bounds.left + half,
            bounds.top + half,
            bounds.right - half,
            bounds.bottom - half,
            radius,
            radius,
            paint,
        )
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        /** As on the cards of the control center. */
        val Colors =
            intArrayOf(
                Color.argb(.28f, 1f, 1f, 1f),
                Color.argb(.1f, 1f, 1f, 1f),
                Color.argb(.1f, 1f, 1f, 1f),
                Color.argb(.2f, 1f, 1f, 1f),
            )
        val Stops = floatArrayOf(0f, .3f, .7f, 1f)
    }
}
