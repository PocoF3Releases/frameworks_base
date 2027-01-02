/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.bluetooth.BluetoothManager
import android.view.LayoutInflater
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.android.systemui.accessibility.hearingaid.HearingDevicesDialogDelegate
import com.android.systemui.res.R
import kotlinx.coroutines.awaitCancellation

/** Hearing devices with their presets and volumes, in the views of the dialog of AOSP. */
internal class HearingDevicesSubmenu(
    private val host: SubmenuHost,
    private val controls: HearingDevicesDialogDelegate,
) : Submenu {
    private var isAttached = false

    override val title: String
        get() = host.dialog.context.getString(R.string.quick_settings_hearing_devices_dialog_title)

    /** There are no devices to show then. */
    override val notice: String? by lazy {
        val context = host.dialog.context
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        context.getString(R.string.bt_is_off).takeIf { adapter?.isEnabled != true }
    }

    override val content: @Composable () -> Unit = {
        AndroidView(
            factory = {
                LayoutInflater.from(it)
                    .inflate(R.layout.hearing_devices_tile_dialog, /* root= */ null)
            },
            modifier = Modifier.fillMaxWidth(),
        )
        // The controls look for their views in the dialog, which are only there now.
        LaunchedEffect(Unit) {
            isAttached = true
            controls.attach(host.dialog)
        }
    }

    override fun onAction() = controls.openSettings(host.dialog)

    override suspend fun activate() {
        try {
            awaitCancellation()
        } finally {
            if (isAttached) controls.onStop(host.dialog)
        }
    }
}
