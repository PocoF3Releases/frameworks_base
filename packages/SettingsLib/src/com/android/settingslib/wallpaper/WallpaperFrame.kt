/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.wallpaper

import android.app.WallpaperColors
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.Size
import androidx.annotation.VisibleForTesting
import androidx.core.graphics.ColorUtils
import kotlin.math.max
import kotlin.math.min

/** Draws a picture as a photo on a plain wall, so the clock above it has nothing behind it. */
object WallpaperFrame {
    private const val LIGHT = 0xFFF7F8F6.toInt()
    private const val DARK = 0xFF1C2120.toInt()

    // The photo, as parts of an upright screen: below the clock and above the shortcuts
    private const val LEFT = .072f
    private const val TOP = .303f
    private const val BOTTOM = .77f
    private const val CORNER = .05f

    /**
     * A copy of [picture] as large as [WallpaperGlass] would make it.
     *
     * @param isRtl the lock screen shows the right end of a wide picture then
     * @param zoom how much larger the wallpaper is shown, from its middle
     */
    @JvmStatic
    fun draw(picture: Bitmap, frame: PhotoFrame, screen: Size, isRtl: Boolean, zoom: Float): Bitmap {
        if (frame == PhotoFrame.NONE) return picture
        val size = WallpaperGlass.sizeFor(picture.width, picture.height, screen)
        val result = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        val shown = shownPart(size, screen, isRtl)
        val photo = photoIn(shown, zoom)

        // The middle of the part that would be shown without the frame
        val scale = max(photo.width() / shown.width(), photo.height() / shown.height())
        val toPhoto =
            Matrix().apply {
                setScale(size.width / picture.width.toFloat(), size.height / picture.height.toFloat())
                postTranslate(-shown.centerX(), -shown.centerY())
                postScale(scale, scale)
                postTranslate(photo.centerX(), photo.centerY())
            }
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader =
                    BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                        setLocalMatrix(toPhoto)
                    }
            }
        val corner = shown.width() / zoom * CORNER
        Canvas(result).apply {
            drawColor(colorOf(frame, picture))
            drawRoundRect(photo, corner, corner, paint)
        }
        return result
    }

    /** The part of a wallpaper of this [size] that an upright [screen] shows, without the zoom. */
    @VisibleForTesting
    fun shownPart(size: Size, screen: Size, isRtl: Boolean): RectF {
        val short = min(screen.width, screen.height)
        val long = max(screen.width, screen.height)
        val whole = RectF(0f, 0f, size.width.toFloat(), size.height.toFloat())
        if (short <= 0) return whole
        val ratio = short / long.toFloat()
        val width = min(whole.width(), whole.height() * ratio)
        val height = min(whole.height(), width / ratio)
        val left = if (isRtl) whole.width() - width else 0f
        val top = (whole.height() - height) / 2
        return RectF(left, top, left + width, top + height)
    }

    /** Where the photo goes, so that it has its place on the screen after the [zoom]. */
    @VisibleForTesting
    fun photoIn(shown: RectF, zoom: Float): RectF {
        val width = shown.width() / zoom
        val height = shown.height() / zoom
        val left = shown.centerX() - width / 2
        val top = shown.centerY() - height / 2
        return RectF(
            left + width * LEFT, top + height * TOP,
            left + width * (1 - LEFT), top + height * BOTTOM)
    }

    private fun colorOf(frame: PhotoFrame, picture: Bitmap): Int =
        when (frame) {
            PhotoFrame.DARK -> DARK
            PhotoFrame.PICTURE -> {
                val tone = FloatArray(3)
                val main = WallpaperColors.fromBitmap(picture).primaryColor.toArgb()
                ColorUtils.colorToHSL(main, tone)
                tone[1] = min(tone[1], .45f)
                tone[2] = .84f
                ColorUtils.HSLToColor(tone)
            }
            else -> LIGHT
        }
}
