/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.ViewGroup
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.widget.theme.R
import com.google.android.material.slider.Slider

/** Draws a slider as the thick bar with a round knob that the looks of Settings have. */
object SettingsLookSlider {

    /** To be called after [slider] was enabled or disabled. [context] has the theme of the page. */
    @JvmStatic
    fun applyTo(slider: Slider, context: Context) {
        if (SettingsLook.of(context) == SettingsLook.STOCK) return
        val height = SettingsLook.sizeOf(context, LookR.attr.settingsLookSliderHeight, 0)
        val knob = SettingsLook.sizeOf(context, LookR.attr.settingsLookSliderThumb, 0)
        val thumb = maxOf(height, knob)
        slider.trackHeight = height
        slider.trackInsideCornerSize = 0
        slider.trackStopIndicatorSize = 0
        slider.thumbTrackGapSize = 0
        slider.thumbWidth = thumb
        slider.thumbHeight = thumb
        slider.haloRadius = 0
        // A slider that draws its own track, such as one with all colors, has an invisible one.
        if (slider.trackActiveTintList.defaultColor != Color.TRANSPARENT) {
            val off = context.getColorStateList(R.color.settingslib_look_slider_track)
            slider.trackActiveTintList =
                if (slider.isEnabled) {
                    context.getColorStateList(R.color.settingslib_look_accent_text)
                } else {
                    off
                }
            slider.trackInactiveTintList = off
        }
        slider.setCustomThumbDrawable(
            if (slider.isEnabled) context.getDrawable(R.drawable.settingslib_look_slider_thumb)!!
            else disabledThumb(context, height, knob))
    }

    /**
     * A gray knob on the round end of the track. Its colors are opaque, as the see-through ones of
     * some looks would show the edge of the track below it.
     */
    private fun disabledThumb(context: Context, height: Int, knob: Int): Drawable {
        val card = SettingsLook.colorOf(context, LookR.attr.settingsLookCardColor, Color.GRAY)
        val track =
            ColorUtils.compositeColors(
                SettingsLook.colorOf(context, LookR.attr.settingsLookTrackColor, Color.GRAY),
                ColorUtils.setAlphaComponent(card, 0xFF),
            )
        val text =
            SettingsLook.colorOf(context, LookR.attr.settingsLookSecondaryTextColor, Color.GRAY)
        val gray = ColorUtils.blendARGB(track, ColorUtils.compositeColors(text, track), KNOB_PART)
        return LayerDrawable(arrayOf(circle(track), circle(gray))).apply {
            setLayerSize(0, height, height)
            setLayerGravity(0, Gravity.CENTER)
            setLayerSize(1, knob, knob)
            setLayerGravity(1, Gravity.CENTER)
        }
    }

    private fun circle(@ColorInt color: Int) =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }

    private const val KNOB_PART = 0.6f

    /**
     * Lets the track of [slider] start and end where the texts of its row do, and not after the
     * empty space at its sides. To be called after its neighbors were shown or hidden, as a button
     * beside it needs that space for touches.
     */
    @JvmStatic
    fun alignWithText(slider: Slider, context: Context) {
        if (SettingsLook.of(context) == SettingsLook.STOCK) return
        val line = slider.parent as? ViewGroup ?: return
        val space = (slider.trackSidePadding - slider.trackHeight / 2).coerceAtLeast(0)
        val place = line.indexOfChild(slider)
        val hasBefore = (0 until place).any { line.getChildAt(it).isVisible }
        val hasAfter = (place + 1 until line.childCount).any { line.getChildAt(it).isVisible }
        slider.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            marginStart = if (hasBefore) 0 else -space
            marginEnd = if (hasAfter) 0 else -space
        }
    }
}
