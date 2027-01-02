/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.internal.logging.UiEventLogger
import com.android.settingslib.bluetooth.LocalBluetoothLeBroadcast
import com.android.systemui.bluetooth.qsdialog.BluetoothDetailsActions
import com.android.systemui.bluetooth.qsdialog.BluetoothDetailsContentManager.Companion.ACTION_AUDIO_SHARING
import com.android.systemui.bluetooth.qsdialog.BluetoothDetailsContentManager.Companion.ACTION_PAIR_NEW_DEVICE
import com.android.systemui.bluetooth.qsdialog.BluetoothDetailsContentManager.Companion.ACTION_PREVIOUSLY_CONNECTED_DEVICE
import com.android.systemui.bluetooth.qsdialog.BluetoothDetailsContentManager.Companion.EXTRA_SHOW_FRAGMENT_ARGUMENTS
import com.android.systemui.bluetooth.qsdialog.BluetoothDetailsContentManager.Companion.PROGRESS_BAR_ANIMATION_DURATION_MS
import com.android.systemui.bluetooth.qsdialog.BluetoothTileDialogUiEvent
import com.android.systemui.bluetooth.qsdialog.DeviceItem
import com.android.systemui.bluetooth.qsdialog.DeviceItemClick
import com.android.systemui.bluetooth.qsdialog.DeviceItemType
import com.android.systemui.bluetooth.ui.viewModel.BluetoothDetailsContentViewModel
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.res.R
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

/** The Bluetooth devices, with the data and the actions of the dialog of AOSP. */
class BluetoothSubmenu
@AssistedInject
constructor(
    @Assisted private val host: SubmenuHost,
    @Assisted private val viewModel: BluetoothDetailsContentViewModel,
    private val uiEventLogger: UiEventLogger,
) : Submenu, BluetoothDetailsActions {
    private val details = viewModel.createInitialDetailsUIState()
    private var state by mutableStateOf(BluetoothSubmenuState())
    /** What the switch was set to, until Bluetooth is there. */
    private var requested by mutableStateOf<Boolean?>(null)

    override val bluetoothStateToggle = MutableSharedFlow<Boolean?>(extraBufferCapacity = 1)
    override val bluetoothAutoOnToggle = MutableSharedFlow<Boolean?>(extraBufferCapacity = 1)
    override val deviceItemClick = MutableSharedFlow<DeviceItemClick?>(extraBufferCapacity = 1)
    override val contentHeight = emptyFlow<Int?>()

    private val context: Context
        get() = host.dialog.context

    override val title: String
        get() = context.getString(R.string.quick_settings_bluetooth_label)

    override val toggle: SubmenuTrailing.Toggle
        get() = SubmenuTrailing.Toggle(requested ?: (state.isEnabled == true))

    override val sections: List<SubmenuSection>
        get() = bluetoothSections(state, context)

    override val notice: String?
        get() =
            when {
                state.isEnabled == false -> context.getString(R.string.bt_is_off)
                state.isEnabled == true && state.devices?.isEmpty() == true ->
                    context.getString(R.string.quick_settings_bluetooth_detail_empty_text)
                else -> null
            }

    override fun onToggle(isChecked: Boolean) {
        uiEventLogger.log(BluetoothTileDialogUiEvent.BLUETOOTH_TOGGLE_CLICKED)
        requested = isChecked
        bluetoothStateToggle.tryEmit(isChecked)
    }

    override fun onRowClick(row: SubmenuRow) {
        when (row.key) {
            SEE_ALL_KEY -> {
                uiEventLogger.log(BluetoothTileDialogUiEvent.SEE_ALL_CLICKED)
                startSettings(Intent(ACTION_PREVIOUSLY_CONNECTED_DEVICE))
            }
            PAIR_KEY -> {
                uiEventLogger.log(BluetoothTileDialogUiEvent.PAIR_NEW_DEVICE_CLICKED)
                startSettings(Intent(ACTION_PAIR_NEW_DEVICE))
            }
            SHARING_KEY -> {
                uiEventLogger.log(
                    BluetoothTileDialogUiEvent.BLUETOOTH_AUDIO_SHARING_BUTTON_CLICKED
                )
                val arguments =
                    Bundle().apply {
                        putBoolean(LocalBluetoothLeBroadcast.EXTRA_START_LE_AUDIO_SHARING, true)
                    }
                startSettings(
                    Intent(ACTION_AUDIO_SHARING).putExtra(EXTRA_SHOW_FRAGMENT_ARGUMENTS, arguments)
                )
            }
            else -> {
                uiEventLogger.log(BluetoothTileDialogUiEvent.DEVICE_CLICKED)
                onDeviceClick(row, DeviceItemClick.Target.ENTIRE_ROW)
            }
        }
    }

    override fun onRowTrailingClick(row: SubmenuRow) {
        if (row.key == AUTO_ON_KEY) {
            uiEventLogger.log(BluetoothTileDialogUiEvent.BLUETOOTH_AUTO_ON_TOGGLE_CLICKED)
            bluetoothAutoOnToggle.tryEmit(state.autoOn?.isEnabled != true)
        } else {
            onDeviceClick(row, DeviceItemClick.Target.ACTION_ICON)
        }
    }

    private fun onDeviceClick(row: SubmenuRow, target: DeviceItemClick.Target) {
        val device = state.devices?.find { it.key == row.key } ?: return
        deviceItemClick.tryEmit(DeviceItemClick(device, host.view, target))
    }

    override fun onAction() = startSettings(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

    override fun startSettingsActivity(intent: Intent, view: View) = startSettings(intent)

    private fun startSettings(intent: Intent) =
        host.startActivity(
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )

    override suspend fun activate() {
        uiEventLogger.log(BluetoothTileDialogUiEvent.BLUETOOTH_TILE_DIALOG_SHOWN)
        coroutineScope {
            launch { viewModel.updateDetails(host.dialog, details, this@BluetoothSubmenu) }
            combine(
                    details.deviceItem,
                    details.bluetoothState,
                    details.bluetoothAutoOn,
                    details.audioSharingButton,
                    isLoading(),
                ) { devices, bluetooth, autoOn, sharing, isLoading ->
                    BluetoothSubmenuState(
                        isEnabled = bluetooth?.isEnabled,
                        devices = devices?.deviceItem,
                        canSeeAll = devices?.showSeeAll == true,
                        canPair = devices?.showPairNewDevice == true,
                        // The dialog has it only while Bluetooth is off too.
                        autoOn =
                            autoOn.takeIf {
                                bluetooth?.uiProperties?.autoOnToggleVisibility == View.VISIBLE
                            },
                        sharing = sharing?.takeIf { it.visibility == View.VISIBLE },
                        isLoading = isLoading,
                    )
                }
                .collect {
                    state = it
                    if (it.isEnabled == requested) requested = null
                }
        }
    }

    /** Stays a moment after the list is there, as in the dialog, so that it doesn't flicker. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun isLoading(): Flow<Boolean> =
        details.shouldAnimateProgressBar
            .transformLatest {
                if (it != true) delay(PROGRESS_BAR_ANIMATION_DURATION_MS)
                emit(it == true)
            }
            .onStart { emit(false) }
            .distinctUntilChanged()

    @AssistedFactory
    interface Factory {
        fun create(host: SubmenuHost, viewModel: BluetoothDetailsContentViewModel): BluetoothSubmenu
    }
}

/** What is known of Bluetooth, null where it isn't yet. */
internal data class BluetoothSubmenuState(
    val isEnabled: Boolean? = null,
    val devices: List<DeviceItem>? = null,
    val canSeeAll: Boolean = false,
    val canPair: Boolean = false,
    val autoOn: BluetoothDetailsContentViewModel.BluetoothAutoOn? = null,
    val sharing: BluetoothDetailsContentViewModel.AudioSharingButton? = null,
    val isLoading: Boolean = false,
)

/** The connected devices, the other known ones, and what else the dialog of AOSP offers. */
internal fun bluetoothSections(
    state: BluetoothSubmenuState,
    context: Context,
): List<SubmenuSection> {
    val (connected, saved) =
        state.devices
            .orEmpty()
            .filter { state.isEnabled != false }
            .distinctBy { it.key }
            .partition { it.isConnected }
    val savedRows = saved.map { it.toRow(context) }.toMutableList()
    if (state.canSeeAll && state.isEnabled != false) {
        savedRows +=
            SubmenuRow(
                key = SEE_ALL_KEY,
                title = context.getString(R.string.see_all_bluetooth_devices),
                icon = Icon.Resource(R.drawable.ic_arrow_forward, contentDescription = null),
            )
    }
    val actions = buildList {
        if (state.canPair) {
            add(
                SubmenuRow(
                    key = PAIR_KEY,
                    title = context.getString(R.string.pair_new_bluetooth_devices),
                    icon = Icon.Resource(R.drawable.ic_add, contentDescription = null),
                )
            )
        }
        state.sharing?.let { sharing ->
            add(
                SubmenuRow(
                    key = SHARING_KEY,
                    title = sharing.label.orEmpty(),
                    icon =
                        Icon.Resource(
                            R.drawable.ic_bt_le_audio_sharing_18dp,
                            contentDescription = null,
                        ),
                    isActive = sharing.isActive,
                )
            )
        }
        state.autoOn?.let {
            add(
                SubmenuRow(
                    key = AUTO_ON_KEY,
                    title = context.getString(R.string.turn_on_bluetooth_auto_tomorrow),
                    summary = context.getString(it.infoResId),
                    icon = Icon.Resource(R.drawable.ic_info_outline, contentDescription = null),
                    isClickable = false,
                    trailing = SubmenuTrailing.Toggle(it.isEnabled),
                )
            )
        }
    }
    return listOf(
            SubmenuSection("connected", connected.map { it.toRow(context) }),
            SubmenuSection(
                "saved",
                savedRows,
                context.getString(R.string.qs_submenu_paired_devices),
                isLoading = state.isLoading || (state.isEnabled == true && state.devices == null),
            ),
            SubmenuSection("actions", actions),
        )
        .filter { it.isShown }
}

/** A row that connects or disconnects the device, with a button to its settings. */
internal fun DeviceItem.toRow(context: Context) =
    SubmenuRow(
        key = key,
        title = deviceName,
        summary = connectionSummary,
        icon = iconWithDescription?.let { (drawable, _) -> Icon.Loaded(drawable, null) },
        isActive = isConnected,
        isEnabled = isEnabled,
        trailing =
            actionIconRes
                .takeIf { it > 0 }
                ?.let {
                    SubmenuTrailing.Button(
                        icon = it,
                        label = context.getString(actionIconAccessibilityLabelRes, deviceName),
                    )
                },
        clickLabel = actionAccessibilityLabel,
    )

private val DeviceItem.key: String
    get() = cachedBluetoothDevice.address

private val DeviceItem.isConnected: Boolean
    get() = type != DeviceItemType.SAVED_BLUETOOTH_DEVICE

internal const val SEE_ALL_KEY = "see_all"
internal const val PAIR_KEY = "pair"
internal const val SHARING_KEY = "audio_sharing"
internal const val AUTO_ON_KEY = "auto_on"
