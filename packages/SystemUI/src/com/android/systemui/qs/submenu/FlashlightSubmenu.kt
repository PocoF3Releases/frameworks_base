/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.systemui.flashlight.ui.composable.FlashlightSliderContainer
import com.android.systemui.flashlight.ui.viewmodel.FlashlightSliderViewModel
import com.android.systemui.res.R

/** How bright the flashlight is, with the slider of the dialog of AOSP. */
internal class FlashlightSubmenu(
    private val host: SubmenuHost,
    private val slider: FlashlightSliderViewModel,
) : Submenu {
    override val title: String
        get() = host.dialog.context.getString(R.string.flashlight_dialog_title)

    override val content: @Composable () -> Unit = {
        Box(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
            FlashlightSliderContainer(slider)
        }
    }

    override val action: String
        get() = host.dialog.context.getString(R.string.flashlight_dialog_turn_off)

    override fun onAction() {
        slider.setFlashlightLevel(0)
        host.dismiss()
    }

    override suspend fun activate() {
        slider.activate()
    }
}
