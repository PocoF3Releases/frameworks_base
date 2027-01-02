/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.content.Context
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.flashlight.shared.model.FlashlightModel
import com.android.systemui.flashlight.ui.viewmodel.FlashlightSliderViewModel
import com.android.systemui.res.R
import kotlin.math.roundToInt

/** How bright the flashlight is, which the view model of the dialog of AOSP knows and sets. */
internal class FlashlightSubmenu(
    private val host: SubmenuHost,
    private val slider: FlashlightSliderViewModel,
) : Submenu {
    private val context: Context
        get() = host.dialog.context

    override val title: String
        get() = context.getString(R.string.flashlight_dialog_title)

    override val sections: List<SubmenuSection>
        get() {
            val level = slider.currentFlashlightLevel ?: return emptyList()
            val row = flashlightRow(level, slider.isFlashlightAdjustable, context)
            val withHaptics = row.slider?.copy(haptics = slider.hapticsViewModelFactory)
            return listOf(SubmenuSection("level", listOf(row.copy(slider = withHaptics))))
        }

    override val action: String
        get() = context.getString(R.string.flashlight_dialog_turn_off)

    override fun onRowSlide(row: SubmenuRow, value: Float, isFinished: Boolean) {
        val level = value.roundToInt()
        if (isFinished) slider.setFlashlightLevel(level)
        else slider.setFlashlightLevelTemporary(level)
    }

    override fun onAction() {
        slider.setFlashlightLevel(0)
        host.dismiss()
    }

    override suspend fun activate() {
        slider.activate()
    }
}

/** The slider for [level]. It is at 0 while the flashlight is off, which keeps its last level. */
internal fun flashlightRow(
    level: FlashlightModel.Available.Level,
    canChange: Boolean,
    context: Context,
) =
    SubmenuRow(
        key = "level",
        title = "",
        slider =
            SubmenuSlider(
                value = if (level.enabled) level.level.toFloat() else 0f,
                range = 0f..level.max.toFloat(),
                label = context.getString(R.string.flashlight_dialog_title),
                icon =
                    Icon.Resource(
                        R.drawable.ic_dynamic_island_flashlight,
                        contentDescription = null,
                    ),
                tileSpec = "flashlight",
                isEnabled = canChange,
                isLarge = true,
            ),
    )
