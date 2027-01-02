/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget

import android.content.Context
import android.graphics.Color
import android.view.ViewGroup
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
            context.getDrawable(
                if (slider.isEnabled) R.drawable.settingslib_look_slider_thumb
                else R.drawable.settingslib_look_slider_thumb_disabled)!!)
    }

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
