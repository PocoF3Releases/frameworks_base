/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.bluetooth.AudioInputControl.MUTE_MUTED
import android.bluetooth.BluetoothHapPresetInfo
import android.graphics.drawable.ColorDrawable
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.settingslib.bluetooth.CachedBluetoothDevice
import com.android.settingslib.bluetooth.HearingAidInfo.DeviceSide.SIDE_LEFT
import com.android.settingslib.bluetooth.hearingdevices.ui.ExpandableControlUi.Companion.SIDE_UNIFIED
import com.android.settingslib.bluetooth.hearingdevices.ui.PresetUi
import com.android.systemui.SysuiTestCase
import com.android.systemui.accessibility.hearingaid.HearingDevicesDialogDelegate
import com.android.systemui.bluetooth.qsdialog.DeviceItem
import com.android.systemui.bluetooth.qsdialog.DeviceItemType
import com.android.systemui.bluetooth.ui.viewModel.BluetoothDetailsContentViewModel.AudioSharingButton
import com.android.systemui.bluetooth.ui.viewModel.BluetoothDetailsContentViewModel.BluetoothAutoOn
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.flashlight.shared.model.FlashlightModel
import com.android.systemui.qs.panels.shared.model.ModularQsStyle
import com.android.systemui.res.R
import com.android.systemui.statusbar.policy.ui.dialog.viewmodel.ModeTileViewModel
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@SmallTest
@RunWith(AndroidJUnit4::class)
class SubmenuRowsTest : SysuiTestCase() {
    @Test
    fun onlyThreeStylesHaveSubmenus() {
        assertThat(ModularQsStyle.entries.filter { it.hasSubmenus })
            .containsExactly(
                ModularQsStyle.COLOR_OS,
                ModularQsStyle.ONE_UI,
                ModularQsStyle.HYPER_OS,
            )
    }

    @Test
    fun bluetooth_connectedDevicesComeFirst() {
        val sections =
            bluetoothSections(
                BluetoothSubmenuState(
                    isEnabled = true,
                    devices =
                        listOf(
                            device("a", DeviceItemType.ACTIVE_MEDIA_BLUETOOTH_DEVICE),
                            device("b", DeviceItemType.CONNECTED_BLUETOOTH_DEVICE),
                            device("c", DeviceItemType.SAVED_BLUETOOTH_DEVICE),
                        ),
                    canSeeAll = true,
                    canPair = true,
                ),
                context,
            )

        assertThat(sections.map { section -> section.rows.map { it.key } })
            .containsExactly(listOf("a", "b"), listOf("c", SEE_ALL_KEY), listOf(PAIR_KEY))
            .inOrder()
        assertThat(sections[0].rows.all { it.isActive }).isTrue()
        assertThat(sections[1].rows.none { it.isActive }).isTrue()
    }

    @Test
    fun bluetooth_deviceHasItsStateAndSettings() {
        val item = device("a", DeviceItemType.SAVED_BLUETOOTH_DEVICE).copy(isEnabled = false)

        val row =
            bluetoothSections(BluetoothSubmenuState(true, listOf(item)), context)
                .single()
                .rows
                .single()

        assertThat(row.title).isEqualTo("Name a")
        assertThat(row.summary).isEqualTo("Summary a")
        assertThat(row.isEnabled).isFalse()
        assertThat((row.trailing as SubmenuTrailing.Button).icon)
            .isEqualTo(R.drawable.ic_settings_24dp)
    }

    @Test
    fun bluetooth_off_onlyOffersToTurnItOnTomorrow() {
        val sections =
            bluetoothSections(
                BluetoothSubmenuState(
                    isEnabled = false,
                    devices = listOf(device("a", DeviceItemType.SAVED_BLUETOOTH_DEVICE)),
                    canSeeAll = true,
                    autoOn = BluetoothAutoOn(true, R.string.turn_on_bluetooth_auto_info_enabled),
                ),
                context,
            )

        val row = sections.single().rows.single()
        assertThat(row.key).isEqualTo(AUTO_ON_KEY)
        assertThat(row.isClickable).isFalse()
        assertThat(row.trailing).isEqualTo(SubmenuTrailing.Toggle(isChecked = true))
    }

    @Test
    fun bluetooth_audioSharing_isActiveWhileItRuns() {
        val sections =
            bluetoothSections(
                BluetoothSubmenuState(
                    isEnabled = true,
                    sharing = AudioSharingButton(View.VISIBLE, "Share", isActive = true),
                ),
                context,
            )

        val row = sections.single().rows.single()
        assertThat(row.key).isEqualTo(SHARING_KEY)
        assertThat(row.title).isEqualTo("Share")
        assertThat(row.isActive).isTrue()
    }

    @Test
    fun modes_keepTheirOrder() {
        val rows = modesSections(listOf(mode("1", false), mode("2", true))).single().rows

        assertThat(rows.map { it.key }).containsExactly("1", "2").inOrder()
        assertThat(rows.map { it.isActive }).containsExactly(false, true).inOrder()
        assertThat(rows[1].summary).isEqualTo("State 2")
    }

    @Test
    fun cast_searchesWhileThereIsNoDevice() {
        val section = castDeviceSections(emptyList(), context).single()

        assertThat(section.isLoading).isTrue()
        assertThat(section.isShown).isTrue()
    }

    @Test
    fun cast_deviceWithoutName_isNotBlank() {
        val devices = listOf(CastDeviceRow(key = "0/", name = ""))
        val row = castDeviceSections(devices, context).single().rows.single()

        assertThat(row.title).isNotEmpty()
    }

    @Test
    fun cast_connected_canBeEnded() {
        val rows = castConnectionSections(CastConnection("TV"), context).single().rows

        assertThat(rows[0].title).isEqualTo("TV")
        assertThat(rows[0].isActive).isTrue()
        assertThat(rows[1].key).isEqualTo(DISCONNECT_KEY)
    }

    @Test
    fun cast_volume_isOnlyThereWhereItCanChange() {
        val connection = CastConnection("TV", volume = 3, maxVolume = 9)
        val sections = castConnectionSections(connection, context)

        val slider = sections.single().rows.firstNotNullOf { it.slider }
        assertThat(slider.value).isEqualTo(3f)
        assertThat(slider.range).isEqualTo(0f..9f)
        assertThat(castConnectionSections(CastConnection("TV"), context).single().rows)
            .hasSize(2)
    }

    @Test
    fun flashlight_isAtZeroWhileItIsOff() {
        val on = FlashlightModel.Available.Level(enabled = true, level = 7, max = 45)

        assertThat(flashlightRow(on, true, context).slider?.value).isEqualTo(7f)
        assertThat(flashlightRow(on.copy(enabled = false), true, context).slider?.value)
            .isEqualTo(0f)
    }

    @Test
    fun hearing_withoutDevices_offersToPair() {
        assertThat(hearingDeviceSections(emptyList(), true, context).single().rows.single().key)
            .isEqualTo(PAIR_KEY)
        assertThat(hearingDeviceSections(emptyList(), false, context)).isEmpty()
    }

    @Test
    fun hearing_presetsAreListedWhileOpen() {
        val presets = HearingPresets(SIDE_UNIFIED, listOf("Home", "Street"), listOf(4, 6), 6)
        fun rows(openChoice: String?) =
            hearingControlSections(
                    presets = listOf(presets),
                    ambient = emptyList(),
                    canSplitAmbient = true,
                    isAmbientSplit = false,
                    microphones = listOf("Device", "Phone"),
                    microphone = HearingDevicesDialogDelegate.INPUT_ROUTING_UNAVAILABLE,
                    openChoice = openChoice,
                    context = context,
                )
                .single()
                .rows

        assertThat(rows(null).single().summary).isEqualTo("Street")
        val open = rows("$PRESET_KEY$SIDE_UNIFIED")
        assertThat(open.map { it.title }.drop(1)).containsExactly("Home", "Street").inOrder()
        assertThat(open.map { it.isActive }).containsExactly(false, false, true).inOrder()
    }

    @Test
    fun hearingPresets_pickedOnce_goToTheListener() {
        val picked = mutableListOf<Int>()
        val state = HearingPresetState {}
        state.setListener(
            object : PresetUi.PresetUiListener {
                override fun onPresetChangedFromUi(side: Int, value: Int) {
                    picked += value
                }
            }
        )
        val infos = listOf(4, 6).map { index ->
            mock<BluetoothHapPresetInfo> {
                on { name } doReturn "Preset"
                on { this.index } doReturn index
            }
        }
        state.setupControls(setOf(SIDE_LEFT))
        state.setVisible(true)
        state.setControlList(SIDE_UNIFIED, infos)

        state.onSelect(SIDE_UNIFIED, 1)
        state.onSelect(SIDE_UNIFIED, 1)

        assertThat(picked).containsExactly(6)
        assertThat(state.shown.single().selected).isEqualTo(6)
    }

    @Test
    fun ambientVolume_mutedOrOff_isAtItsLowest() {
        val state = AmbientVolumeState {}
        state.setupSliders(setOf(SIDE_LEFT))
        assertThat(state.shown).isEmpty()
        state.setVisible(true)
        state.setSliderRange(SIDE_UNIFIED, -5, 5)
        state.setSliderValue(SIDE_UNIFIED, 3)
        assertThat(state.shown.single().value).isEqualTo(3)

        state.setSliderValue(SIDE_UNIFIED, 30)
        assertThat(state.shown.single().value).isEqualTo(3)

        state.onMuteClick(SIDE_UNIFIED)
        assertThat(state.getSliderMuteState(SIDE_UNIFIED)).isEqualTo(MUTE_MUTED)
        assertThat(state.shown.single().value).isEqualTo(-5)

        state.onExpandClick()
        assertThat(state.shown.map { it.side }).containsExactly(SIDE_LEFT)
    }

    @Test
    fun hotspot_canOnlyBeTurnedOnWhereItWorks() {
        assertThat(HotspotSubmenuState().canChange).isTrue()
        assertThat(HotspotSubmenuState(isStarting = true).canChange).isFalse()
        assertThat(HotspotSubmenuState(isDataSaverOn = true).canChange).isFalse()
        assertThat(HotspotSubmenuState(isEnabled = true, isDataSaverOn = true).canChange).isTrue()
    }

    @Test
    fun hotspot_withoutName_hasItsLabel() {
        val row = hotspotSections(HotspotSubmenuState(), context).single().rows.single()

        assertThat(row.title).isEqualTo(context.getString(R.string.quick_settings_hotspot_label))
        assertThat(row.summary).isEqualTo(context.getString(R.string.switch_bar_off))
    }

    private fun device(address: String, type: DeviceItemType): DeviceItem {
        val device = mock<CachedBluetoothDevice> { on { this.address } doReturn address }
        return DeviceItem(
            type = type,
            cachedBluetoothDevice = device,
            deviceName = "Name $address",
            connectionSummary = "Summary $address",
            iconWithDescription = ColorDrawable() to "",
            actionIconRes = R.drawable.ic_settings_24dp,
            actionIconAccessibilityLabelRes =
                R.string.accessibility_bluetooth_device_settings_gear_with_name,
        )
    }

    private fun mode(id: String, isOn: Boolean) =
        ModeTileViewModel(
            id = id,
            icon = Icon.Resource(R.drawable.ic_add, null),
            text = "Mode $id",
            subtext = "State $id",
            subtextDescription = "",
            enabled = isOn,
            stateDescription = "",
            onClick = {},
            onLongClick = {},
            onLongClickLabel = "",
        )
}
