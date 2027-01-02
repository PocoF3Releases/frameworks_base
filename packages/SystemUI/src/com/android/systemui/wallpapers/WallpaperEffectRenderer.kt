/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.wallpapers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.util.Log
import android.util.Size
import android.view.View
import android.view.WindowManager
import com.android.internal.R
import com.android.settingslib.wallpaper.WallpaperEffects
import com.android.settingslib.wallpaper.WallpaperFrame
import com.android.settingslib.wallpaper.WallpaperGlass

/** Draws [WallpaperEffects] into a picture, once. Nothing here is for the main thread. */
object WallpaperEffectRenderer {
    private const val TAG = "WallpaperEffectRenderer"
    private const val LIGHT_BLUR = 9
    private const val STRONG_BLUR = 50

    /**
     * A new bitmap with all of [effects] but the dimming, or [picture] itself if there are none or
     * the memory is not enough. [picture] is never changed or recycled.
     */
    @JvmStatic
    fun draw(picture: Bitmap, effects: WallpaperEffects, isZoomed: Boolean, context: Context): Bitmap {
        if (!effects.changesPicture) return picture
        var result = picture
        fun then(step: (Bitmap) -> Bitmap) {
            val next = step(result)
            if (next !== result && result !== picture) result.recycle()
            result = next
        }
        try {
            val bounds =
                context.getSystemService(WindowManager::class.java)!!.currentWindowMetrics.bounds
            val screen = Size(bounds.width(), bounds.height())
            val isRtl =
                context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
            val zoom =
                if (isZoomed) context.resources.getFloat(R.dimen.config_wallpaperMaxScale) else 1f
            then { WallpaperUtils.resizeAndCompress(it, context) }
            if (effects.blur != 0) {
                val radius = if (effects.blur == 1) LIGHT_BLUR else STRONG_BLUR
                then { WallpaperUtils.getBlurredBitmap(it, radius, context) }
            }
            then { drawEffect(it, effects, context) }
            then { WallpaperGlass.draw(it, effects.glass, effects.glassStrength, screen) }
            then { WallpaperFrame.draw(it, effects.frame, screen, isRtl, zoom) }
            return result
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "The wallpaper stays without effects", e)
        } catch (e: RuntimeException) {
            Log.w(TAG, "The wallpaper stays without effects", e)
        }
        if (result !== picture) result.recycle()
        return picture
    }

    /** How the result of [draw] is put on the screen, or null for the picture as it is. */
    @JvmStatic
    fun paintFor(effects: WallpaperEffects): Paint? {
        if (!effects.changesPicture && effects.dim == 0) return null
        return Paint(Paint.FILTER_BITMAP_FLAG).apply {
            if (effects.dim != 0) {
                val light = 1f - effects.dim / 100f
                colorFilter =
                    ColorMatrixColorFilter(ColorMatrix().apply { setScale(light, light, light, 1f) })
            }
        }
    }

    private fun drawEffect(picture: Bitmap, effects: WallpaperEffects, context: Context): Bitmap =
        when (effects.effect) {
            1 -> WallpaperUtils.getFilmGrain(picture, context)
            2 -> WallpaperUtils.getChromaticAberrationEffect(picture)
            WallpaperEffects.EFFECT_VIGNETTE ->
                WallpaperUtils.getVignetteEffect(picture, effects.vignette / 100f)
            WallpaperEffects.EFFECT_PIXELATION ->
                WallpaperUtils.getPixelationEffect(picture, effects.pixelation)
            WallpaperEffects.EFFECT_SATURATION ->
                WallpaperUtils.getSaturationEffect(picture, effects.saturation / 100f)
            6 -> WallpaperUtils.getSepiaEffect(picture)
            7 -> WallpaperUtils.getSharpenEffect(picture)
            8 -> WallpaperUtils.getGrayscaleEffect(picture)
            9 -> WallpaperUtils.getNegativeEffect(picture)
            10 -> WallpaperUtils.getRadialBlurEffect(picture)
            WallpaperEffects.EFFECT_POSTERIZE ->
                WallpaperUtils.getPosterizeEffect(picture, effects.posterize)
            else -> picture
        }
}
