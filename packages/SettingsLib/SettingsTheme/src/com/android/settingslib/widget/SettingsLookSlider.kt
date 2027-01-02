/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget

import android.content.Context
import android.graphics.Color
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
}
