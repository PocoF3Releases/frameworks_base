/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.bluetooth.AudioInputControl.MUTE_DISABLED
import android.bluetooth.AudioInputControl.MUTE_MUTED
import android.bluetooth.AudioInputControl.MUTE_NOT_MUTED
import android.bluetooth.BluetoothHapClient.PRESET_INDEX_UNAVAILABLE
import android.bluetooth.BluetoothHapPresetInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.settingslib.bluetooth.hearingdevices.ui.AmbientVolumeUi
import com.android.settingslib.bluetooth.hearingdevices.ui.ExpandableControlUi.Companion.SIDE_UNIFIED
import com.android.settingslib.bluetooth.hearingdevices.ui.ExpandableControlUi.Companion.VALID_SIDES
import com.android.settingslib.bluetooth.hearingdevices.ui.PresetUi
import com.android.systemui.accessibility.hearingaid.HearingDevicesUiEvent

/** The volume of the surroundings for one side, or for both as [SIDE_UNIFIED]. */
internal data class AmbientVolume(
    val side: Int,
    val min: Int = 0,
    val max: Int = 1,
    val value: Int = 0,
    val isEnabled: Boolean = true,
    val mute: Int = MUTE_NOT_MUTED,
)

/** What the controller of the surroundings shows, kept as state in place of views. */
internal class AmbientVolumeState(private val log: (HearingDevicesUiEvent) -> Unit) :
    AmbientVolumeUi {
    private var listener: AmbientVolumeUi.AmbientVolumeUiListener? = null
    private var volumes by mutableStateOf(emptyMap<Int, AmbientVolume>())
    private var isShown by mutableStateOf(false)
    private var expandable by mutableStateOf(true)
    private var expanded by mutableStateOf(false)

    /** One for both sides, or one for each of them. */
    val shown: List<AmbientVolume>
        get() =
            if (!isShown) emptyList()
            else VALID_SIDES.filter { (it == SIDE_UNIFIED) != expanded }.mapNotNull { volumes[it] }

    /** The user has let go of the slider for [side]. */
    fun onSlide(side: Int, value: Int) {
        log(
            if (side == SIDE_UNIFIED) HearingDevicesUiEvent.HEARING_DEVICES_AMBIENT_CHANGE_UNIFIED
            else HearingDevicesUiEvent.HEARING_DEVICES_AMBIENT_CHANGE_SEPARATED
        )
        listener?.onSliderValueChange(side, value)
    }

    fun onMuteClick(side: Int) {
        val isMuted =
            when (getSliderMuteState(side)) {
                MUTE_DISABLED -> return
                MUTE_MUTED -> false
                else -> true
            }
        setSliderMuteState(side, if (isMuted) MUTE_MUTED else MUTE_NOT_MUTED)
        log(
            if (isMuted) HearingDevicesUiEvent.HEARING_DEVICES_AMBIENT_MUTE
            else HearingDevicesUiEvent.HEARING_DEVICES_AMBIENT_UNMUTE
        )
        listener?.onSliderMuteIconClick(side, isMuted)
    }

    fun onExpandClick() {
        if (!expandable) return
        expanded = !expanded
        log(
            if (expanded) HearingDevicesUiEvent.HEARING_DEVICES_AMBIENT_EXPAND_CONTROLS
            else HearingDevicesUiEvent.HEARING_DEVICES_AMBIENT_COLLAPSE_CONTROLS
        )
        listener?.onExpandIconClick()
    }

    private fun change(side: Int, change: (AmbientVolume) -> AmbientVolume) {
        volumes[side]?.let { volumes = volumes + (side to change(it)) }
    }

    override fun setListener(listener: AmbientVolumeUi.AmbientVolumeUiListener?) {
        this.listener = listener
    }

    override fun setVisible(visible: Boolean) {
        isShown = visible
    }

    override fun setControlExpandable(expandable: Boolean) {
        this.expandable = expandable
        if (!expandable) expanded = false
    }

    override fun isControlExpandable(): Boolean = expandable

    override fun setControlExpanded(expanded: Boolean) {
        this.expanded = expanded
    }

    override fun isControlExpanded(): Boolean = expanded

    override fun setupSliders(sides: Set<Int>) {
        volumes = (sides + SIDE_UNIFIED).associateWith { volumes[it] ?: AmbientVolume(it) }
    }

    override fun setSliderEnabled(side: Int, enabled: Boolean) =
        change(side) { it.copy(isEnabled = enabled, value = if (enabled) it.value else it.min) }

    override fun setSliderValue(side: Int, value: Int) =
        change(side) { if (value in it.min..it.max) it.copy(value = value) else it }

    override fun setSliderRange(side: Int, min: Int, max: Int) =
        change(side) { it.copy(min = min, max = max, value = it.value.coerceIn(min, max)) }

    override fun setSliderMuteState(side: Int, muteState: Int) =
        change(side) {
            it.copy(mute = muteState, value = if (muteState == MUTE_MUTED) it.min else it.value)
        }

    override fun getSliderMuteState(side: Int): Int = volumes[side]?.mute ?: MUTE_DISABLED
}

/** The presets to choose from for one side, or for both as [SIDE_UNIFIED]. */
internal data class HearingPresets(
    val side: Int,
    val names: List<String> = emptyList(),
    /** What the device calls them, in the same order. */
    val indices: List<Int> = emptyList(),
    val selected: Int = PRESET_INDEX_UNAVAILABLE,
    val isEnabled: Boolean = true,
)

/** What the controller of the presets shows, kept as state in place of views. */
internal class HearingPresetState(private val log: (HearingDevicesUiEvent) -> Unit) : PresetUi {
    private var listener: PresetUi.PresetUiListener? = null
    private var presets by mutableStateOf(emptyMap<Int, HearingPresets>())
    private var isShown by mutableStateOf(false)
    private var expanded by mutableStateOf(false)

    val shown: List<HearingPresets>
        get() =
            if (!isShown) emptyList()
            else VALID_SIDES.filter { (it == SIDE_UNIFIED) != expanded }.mapNotNull { presets[it] }

    /** The user has picked the preset at [position] of the list for [side]. */
    fun onSelect(side: Int, position: Int) {
        val index = presets[side]?.indices?.getOrNull(position) ?: return
        if (index == getControlValue(side)) return
        setControlValue(side, index)
        log(
            if (side == SIDE_UNIFIED) HearingDevicesUiEvent.HEARING_DEVICES_PRESET_SELECT
            else HearingDevicesUiEvent.HEARING_DEVICES_PRESET_SELECT_SEPARATED
        )
        listener?.onPresetChangedFromUi(side, index)
    }

    private fun change(side: Int, change: (HearingPresets) -> HearingPresets) {
        presets[side]?.let { presets = presets + (side to change(it)) }
    }

    override fun setListener(listener: PresetUi.PresetUiListener?) {
        this.listener = listener
    }

    override fun setVisible(visible: Boolean) {
        isShown = visible
    }

    override fun setControlExpanded(expanded: Boolean) {
        this.expanded = expanded
    }

    override fun isControlExpanded(): Boolean = expanded

    override fun setupControls(sides: Set<Int>) {
        presets = (sides + SIDE_UNIFIED).associateWith { presets[it] ?: HearingPresets(it) }
    }

    override fun setControlEnabled(side: Int, enabled: Boolean) =
        change(side) { it.copy(isEnabled = enabled) }

    override fun setControlList(side: Int, presetInfos: List<BluetoothHapPresetInfo>) =
        change(side) { old ->
            old.copy(
                names = presetInfos.map { it.name },
                indices = presetInfos.map { it.index },
                isEnabled = old.isEnabled && presetInfos.isNotEmpty(),
            )
        }

    override fun setControlValue(side: Int, presetIndex: Int) =
        change(side) { it.copy(selected = presetIndex) }

    override fun getControlValue(side: Int): Int =
        presets[side]?.selected ?: PRESET_INDEX_UNAVAILABLE
}
