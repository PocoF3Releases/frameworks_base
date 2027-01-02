/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget

import android.view.View
import android.widget.TextView
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.widget.theme.R
import com.google.android.material.materialswitch.MaterialSwitch

/** Draws a switch that has a fixed style as SettingslibSwitchStyle.Expressive.Look does. */
object SettingsLookSwitch {

    @JvmStatic
    fun applyTo(switch: MaterialSwitch) {
        val context = switch.context
        if (SettingsLook.of(context) == SettingsLook.STOCK) return
        switch.thumbDrawable = context.getDrawable(R.drawable.settingslib_look_switch_thumb)
        switch.thumbIconDrawable = null
        switch.thumbTintList = context.getColorStateList(R.color.settingslib_look_switch_thumb)
        switch.trackDrawable = context.getDrawable(R.drawable.settingslib_look_switch_track)
        switch.trackDecorationDrawable = null
        switch.trackTintList = context.getColorStateList(R.color.settingslib_look_switch_track)
        switch.switchMinWidth =
            SettingsLook.sizeOf(
                context, LookR.attr.settingsLookSwitchWidth, switch.switchMinWidth)
    }

    /**
     * Draws the main switch of a page as a card with one row, which it is in all looks. [bar] is
     * the whole item, and [frame] what is filled with the color of the card. One UI has another
     * color for it and for its text while the switch is on.
     */
    @JvmStatic
    fun applyToBar(bar: View, frame: View, title: TextView, summary: TextView?) {
        val context = bar.context
        if (SettingsLook.of(context) == SettingsLook.STOCK) return
        bar.background = null
        val padding =
            SettingsLook.sizeOf(context, LookR.attr.settingsLookRowPadding, frame.paddingStart) -
                SettingsLook.sizeOf(context, LookR.attr.settingsLookSideMargin, 0)
        frame.setBackgroundResource(R.drawable.settingslib_look_main_switch)
        frame.setPaddingRelative(
            padding,
            frame.paddingTop,
            padding + SettingsLook.sizeOf(context, LookR.attr.settingsLookWidgetMarginEnd, 0),
            frame.paddingBottom,
        )
        frame.minimumHeight =
            SettingsLook.sizeOf(
                context, LookR.attr.settingsLookRowMinHeight, frame.minimumHeight)
        title.setTextAppearance(R.style.TextAppearance_SettingsLook_Title)
        title.setTextColor(context.getColorStateList(R.color.settingslib_look_main_switch_text))
        summary?.setTextAppearance(R.style.TextAppearance_SettingsLook_Summary)
    }
}
