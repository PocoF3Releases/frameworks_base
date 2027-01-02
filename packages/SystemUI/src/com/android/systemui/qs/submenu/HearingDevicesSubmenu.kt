/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.bluetooth.AudioInputControl.MUTE_DISABLED
import android.bluetooth.AudioInputControl.MUTE_MUTED
import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.settingslib.R as SettingsLibR
import com.android.settingslib.bluetooth.HearingAidInfo.DeviceSide.SIDE_LEFT
import com.android.settingslib.bluetooth.HearingAidInfo.DeviceSide.SIDE_RIGHT
import com.android.settingslib.bluetooth.hearingdevices.ui.AmbientVolumeUi
import com.android.settingslib.bluetooth.hearingdevices.ui.PresetUi
import com.android.systemui.accessibility.hearingaid.HearingDevicesDialogDelegate
import com.android.systemui.accessibility.hearingaid.HearingDevicesDialogDelegate.INPUT_ROUTING_UNAVAILABLE
import com.android.systemui.accessibility.hearingaid.HearingDevicesInputRoutingController
import com.android.systemui.accessibility.hearingaid.ToolItem
import com.android.systemui.bluetooth.qsdialog.DeviceItem
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.res.R
import kotlin.math.roundToInt
import kotlinx.coroutines.awaitCancellation

/**
 * Hearing devices with their presets, microphone and the volume of the surroundings. The controls
 * of the AOSP dialog listen and act, and give what they would show to this.
 */
internal class HearingDevicesSubmenu(
    private val host: SubmenuHost,
    private val controls: HearingDevicesDialogDelegate,
) : Submenu, HearingDevicesDialogDelegate.Content {
    private val ambient = AmbientVolumeState(controls::logEvent)
    private val presets = HearingPresetState(controls::logEvent)
    private var devices by mutableStateOf<List<DeviceItem>?>(null)
    private var tools by mutableStateOf(emptyList<ToolItem>())
    private var inputRouting by mutableStateOf(INPUT_ROUTING_UNAVAILABLE)
    /** The row whose options are listed below it. */
    private var openChoice by mutableStateOf<String?>(null)
    private var isBluetoothOn by mutableStateOf(true)

    private val context: Context
        get() = host.dialog.context

    override val title: String
        get() = context.getString(R.string.quick_settings_hearing_devices_dialog_title)

    override val notice: String?
        get() =
            when {
                !isBluetoothOn -> context.getString(R.string.bt_is_off)
                devices?.isEmpty() == true ->
                    context.getString(R.string.quick_settings_bluetooth_detail_empty_text)
                else -> null
            }

    override val sections: List<SubmenuSection>
        get() =
            hearingDeviceSections(devices.orEmpty(), controls.canPairNewDevice(), context) +
                hearingControlSections(
                    presets = presets.shown,
                    ambient = ambient.shown,
                    canSplitAmbient = ambient.isControlExpandable(),
                    isAmbientSplit = ambient.isControlExpanded(),
                    microphones =
                        HearingDevicesInputRoutingController.getInputRoutingOptions(context)
                            .toList(),
                    microphone = inputRouting,
                    openChoice = openChoice,
                    context = context,
                ) +
                hearingToolSections(tools, context)

    override fun onRowClick(row: SubmenuRow) {
        val option = row.key.substringAfter(OPTION_MARK, missingDelimiterValue = "").toIntOrNull()
        when {
            option != null -> onOptionClick(row.key.substringBefore(OPTION_MARK), option)
            row.key == PAIR_KEY -> controls.openPairing(host.dialog)
            row.key == SPLIT_KEY -> ambient.onExpandClick()
            row.key == MICROPHONE_KEY || row.key.startsWith(PRESET_KEY) ->
                openChoice = row.key.takeIf { it != openChoice }
            row.key.startsWith(TOOL_KEY) ->
                tools.getOrNull(row.key.removePrefix(TOOL_KEY).toInt())?.let {
                    controls.openTool(it, host.view)
                }
            else -> findDevice(row)?.let { controls.onDeviceItemClicked(it, host.view) }
        }
    }

    private fun onOptionClick(choice: String, option: Int) {
        openChoice = null
        if (choice == MICROPHONE_KEY) {
            if (option == inputRouting) return
            inputRouting = option
            controls.selectInputRouting(option)
        } else {
            presets.onSelect(choice.removePrefix(PRESET_KEY).toInt(), option)
        }
    }

    override fun onRowTrailingClick(row: SubmenuRow) {
        if (row.key.startsWith(AMBIENT_KEY)) {
            ambient.onMuteClick(row.key.removePrefix(AMBIENT_KEY).toInt())
        } else {
            findDevice(row)?.let { controls.onDeviceItemGearClicked(it, host.view) }
        }
    }

    override fun onRowSlide(row: SubmenuRow, value: Float, isFinished: Boolean) {
        // The devices only get it once, as each change takes them a while.
        if (!isFinished) return
        ambient.onSlide(row.key.removePrefix(AMBIENT_KEY).toInt(), value.roundToInt())
    }

    private fun findDevice(row: SubmenuRow): DeviceItem? =
        devices?.find { it.cachedBluetoothDevice.address == row.key }

    override fun onAction() = controls.openSettings(host.dialog)

    override suspend fun activate() {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        isBluetoothOn = adapter?.isEnabled == true
        controls.attach(host.dialog, this)
        try {
            awaitCancellation()
        } finally {
            controls.onStop(host.dialog)
        }
    }

    override fun showDevices(devices: List<DeviceItem>) {
        this.devices = devices
    }

    override fun showTools(tools: List<ToolItem>) {
        this.tools = tools
    }

    override fun showInputRouting(position: Int) {
        inputRouting = position
    }

    override fun getPresetUi(): PresetUi = presets

    override fun getAmbientVolumeUi(): AmbientVolumeUi = ambient
}

internal fun hearingDeviceSections(
    devices: List<DeviceItem>,
    canPair: Boolean,
    context: Context,
): List<SubmenuSection> {
    val rows = devices.distinctBy { it.cachedBluetoothDevice.address }.map { it.toRow(context) }
    val pair =
        SubmenuRow(
            key = PAIR_KEY,
            title = context.getString(R.string.quick_settings_pair_hearing_devices),
            icon = Icon.Resource(R.drawable.ic_add, contentDescription = null),
        )
    return listOf(
            SubmenuSection("devices", rows),
            SubmenuSection("pair", listOfNotNull(pair.takeIf { canPair })),
        )
        .filter { it.isShown }
}

/**
 * @param microphone the place of the one for calls in [microphones], or [INPUT_ROUTING_UNAVAILABLE]
 * @param openChoice the key of the row whose options are listed
 */
internal fun hearingControlSections(
    presets: List<HearingPresets>,
    ambient: List<AmbientVolume>,
    canSplitAmbient: Boolean,
    isAmbientSplit: Boolean,
    microphones: List<String>,
    microphone: Int,
    openChoice: String?,
    context: Context,
): List<SubmenuSection> {
    val choices = buildList {
        presets.forEach {
            val name =
                when (it.side) {
                    SIDE_LEFT -> R.string.hearing_devices_preset_label_left
                    SIDE_RIGHT -> R.string.hearing_devices_preset_label_right
                    else -> R.string.hearing_devices_preset_label
                }
            addChoice(
                key = "$PRESET_KEY${it.side}",
                title = context.getString(name),
                icon = R.drawable.ic_hearing_device_preset,
                options = it.names,
                selected = it.indices.indexOf(it.selected),
                isEnabled = it.isEnabled,
                openChoice = openChoice,
            )
        }
        if (microphone in microphones.indices) {
            addChoice(
                key = MICROPHONE_KEY,
                title = context.getString(R.string.hearing_devices_input_routing_label),
                icon = R.drawable.ic_mic_expressive,
                options = microphones,
                selected = microphone,
                isEnabled = true,
                openChoice = openChoice,
            )
        }
    }
    val volumes = ambient.map { it.toRow(context) }.toMutableList()
    if (volumes.isNotEmpty() && canSplitAmbient) {
        volumes +=
            SubmenuRow(
                key = SPLIT_KEY,
                title =
                    context.getString(
                        if (isAmbientSplit) R.string.hearing_devices_ambient_collapse_controls
                        else R.string.hearing_devices_ambient_expand_controls
                    ),
                icon =
                    Icon.Resource(R.drawable.ic_hearing_device_expand, contentDescription = null),
            )
    }
    return listOf(
            SubmenuSection("choices", choices),
            SubmenuSection(
                "ambient",
                volumes,
                context.getString(R.string.hearing_devices_ambient_label),
            ),
        )
        .filter { it.isShown }
}

/** A row with what is [selected], and the options below it while it is open. */
private fun MutableList<SubmenuRow>.addChoice(
    key: String,
    title: String,
    icon: Int,
    options: List<String>,
    selected: Int,
    isEnabled: Boolean,
    openChoice: String?,
) {
    add(
        SubmenuRow(
            key = key,
            title = title,
            summary = options.getOrNull(selected),
            icon = Icon.Resource(icon, contentDescription = null),
            isEnabled = isEnabled,
        )
    )
    if (key != openChoice || !isEnabled) return
    options.forEachIndexed { index, option ->
        add(
            SubmenuRow(
                key = "$key$OPTION_MARK$index",
                title = option,
                icon =
                    Icon.Resource(R.drawable.ic_check, contentDescription = null).takeIf {
                        index == selected
                    },
                isActive = index == selected,
            )
        )
    }
}

private fun AmbientVolume.toRow(context: Context): SubmenuRow {
    val isMuted = mute == MUTE_MUTED
    val (title, label) =
        when (side) {
            SIDE_LEFT ->
                R.string.hearing_devices_ambient_control_left to
                    R.string.hearing_devices_ambient_control_left_description
            SIDE_RIGHT ->
                R.string.hearing_devices_ambient_control_right to
                    R.string.hearing_devices_ambient_control_right_description
            else -> null to R.string.hearing_devices_ambient_control_description
        }
    return SubmenuRow(
        key = "$AMBIENT_KEY$side",
        title = title?.let { context.getString(it) }.orEmpty(),
        trailing =
            if (mute == MUTE_DISABLED) {
                null
            } else {
                SubmenuTrailing.Button(
                    icon =
                        if (isMuted) SettingsLibR.drawable.ic_ambient_mute
                        else SettingsLibR.drawable.ic_ambient_unmute,
                    label =
                        context.getString(
                            if (isMuted) R.string.hearing_devices_ambient_unmute
                            else R.string.hearing_devices_ambient_mute
                        ),
                )
            },
        slider =
            SubmenuSlider(
                value = value.toFloat(),
                range = min.toFloat()..max.toFloat(),
                label = context.getString(label),
                icon = Icon.Resource(R.drawable.ic_hearing_aid, contentDescription = null),
                isEnabled = isEnabled,
            ),
    )
}

internal fun hearingToolSections(tools: List<ToolItem>, context: Context): List<SubmenuSection> =
    listOf(
            SubmenuSection(
                "tools",
                tools.mapIndexed { index, tool ->
                    SubmenuRow(
                        key = "$TOOL_KEY$index",
                        title = tool.toolName,
                        icon = Icon.Loaded(tool.toolIcon, contentDescription = null),
                    )
                },
                context.getString(R.string.hearing_devices_tools_label),
            )
        )
        .filter { it.isShown }

internal const val SPLIT_KEY = "ambient_split"
internal const val MICROPHONE_KEY = "microphone"
internal const val PRESET_KEY = "preset/"
internal const val AMBIENT_KEY = "ambient/"
private const val TOOL_KEY = "tool/"
/** Between the key of a row and the place of one of its options. */
internal const val OPTION_MARK = "#"
