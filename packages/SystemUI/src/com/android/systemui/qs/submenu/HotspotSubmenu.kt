/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.res.R
import com.android.systemui.statusbar.policy.DataSaverController
import com.android.systemui.statusbar.policy.HotspotController
import com.android.systemui.util.icuMessageFormat
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

/** The hotspot with its name and how many devices use it, from what its tile listens to. */
class HotspotSubmenu
@AssistedInject
constructor(
    @Assisted private val host: SubmenuHost,
    private val hotspotController: HotspotController,
    private val dataSaverController: DataSaverController,
    private val wifiManager: WifiManager?,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
) : Submenu {
    private var state by mutableStateOf(HotspotSubmenuState())

    private val context: Context
        get() = host.dialog.context

    override val title: String
        get() = context.getString(R.string.quick_settings_hotspot_label)

    override val toggle: SubmenuTrailing.Toggle
        get() =
            SubmenuTrailing.Toggle(
                isChecked = state.isEnabled || state.isStarting,
                isEnabled = state.canChange,
            )

    override val sections: List<SubmenuSection>
        get() = hotspotSections(state, context)

    override fun onToggle(isChecked: Boolean) {
        if (isChecked == hotspotController.isHotspotEnabled) return
        hotspotController.setHotspotEnabled(isChecked)
        refresh()
    }

    override fun onRowClick(row: SubmenuRow) = onAction()

    override fun onAction() = host.startActivity(Intent(Settings.ACTION_WIFI_TETHER_SETTING))

    override suspend fun activate() {
        val hotspotCallback =
            object : HotspotController.Callback {
                override fun onHotspotChanged(enabled: Boolean, numDevices: Int) = refresh()

                override fun onHotspotAvailabilityChanged(available: Boolean) {
                    if (!available) host.dismiss()
                }
            }
        val dataSaverListener = DataSaverController.Listener { refresh() }
        hotspotController.addCallback(hotspotCallback)
        dataSaverController.addCallback(dataSaverListener)
        try {
            refresh()
            val name = withContext(backgroundDispatcher) { wifiManager?.softApConfiguration?.ssid }
            state = state.copy(name = name)
            awaitCancellation()
        } finally {
            hotspotController.removeCallback(hotspotCallback)
            dataSaverController.removeCallback(dataSaverListener)
        }
    }

    private fun refresh() {
        state =
            state.copy(
                isEnabled = hotspotController.isHotspotEnabled,
                isStarting = hotspotController.isHotspotTransient,
                devices = hotspotController.numConnectedDevices,
                isDataSaverOn = dataSaverController.isDataSaverEnabled,
            )
    }

    @AssistedFactory
    interface Factory {
        fun create(host: SubmenuHost): HotspotSubmenu
    }
}

internal data class HotspotSubmenuState(
    val name: String? = null,
    val isEnabled: Boolean = false,
    val isStarting: Boolean = false,
    val devices: Int = 0,
    val isDataSaverOn: Boolean = false,
) {
    /** It can always be turned off, as with the tile. */
    val canChange: Boolean
        get() = isEnabled || (!isStarting && !isDataSaverOn)
}

internal fun hotspotSections(state: HotspotSubmenuState, context: Context): List<SubmenuSection> {
    val summary =
        when {
            state.isStarting ->
                context.getString(R.string.quick_settings_hotspot_secondary_label_transient)
            state.isEnabled && state.devices > 0 ->
                icuMessageFormat(
                    context.resources,
                    R.string.quick_settings_hotspot_secondary_label_num_devices,
                    state.devices,
                )
            state.isEnabled -> context.getString(R.string.switch_bar_on)
            state.isDataSaverOn ->
                context.getString(
                    R.string.quick_settings_hotspot_secondary_label_data_saver_enabled
                )
            else -> context.getString(R.string.switch_bar_off)
        }
    val row =
        SubmenuRow(
            key = "hotspot",
            title = state.name ?: context.getString(R.string.quick_settings_hotspot_label),
            summary = summary,
            icon =
                Icon.Resource(
                    if (state.isEnabled) R.drawable.ic_internet_hotspot
                    else R.drawable.ic_internet_hotspot_disabled,
                    contentDescription = null,
                ),
            tileSpec = "hotspot",
            isActive = state.isEnabled,
            clickLabel = context.getString(R.string.accessibility_long_click_tile),
        )
    return listOf(SubmenuSection(key = "hotspot", rows = listOf(row)))
}
