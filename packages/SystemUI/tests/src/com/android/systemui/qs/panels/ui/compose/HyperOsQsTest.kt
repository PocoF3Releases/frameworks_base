/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.ui.compose

import android.service.quicksettings.Tile.STATE_ACTIVE
import android.service.quicksettings.Tile.STATE_INACTIVE
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.qs.panels.ui.viewmodel.AccessibilityUiState
import com.android.systemui.qs.panels.ui.viewmodel.TileUiState
import com.android.systemui.res.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class HyperOsQsTest : SysuiTestCase() {
    @Test
    fun cellIsRound_andLongerTilesHaveCorners() {
        val corner = roundCellShape(24.dp).topStart
        val density = Density(2f)
        assertThat(corner.toPx(Size(140f, 140f), density)).isEqualTo(70f)
        assertThat(corner.toPx(Size(160f, 140f), density)).isEqualTo(70f)
        assertThat(corner.toPx(Size(310f, 140f), density)).isEqualTo(48f)
        assertThat(corner.toPx(Size(140f, 310f), density)).isEqualTo(48f)
    }

    @Test
    fun sliderIsOnlyPulledPastItsEnds() {
        assertThat(hyperOsPull(0f)).isEqualTo(0f)
        assertThat(hyperOsPull(.5f)).isEqualTo(0f)
        assertThat(hyperOsPull(1f)).isEqualTo(0f)
        assertThat(hyperOsPull(1.5f)).isGreaterThan(0f)
        assertThat(hyperOsPull(1.5f)).isLessThan(.5f)
        assertThat(hyperOsPull(-.5f)).isWithin(1e-5f).of(-hyperOsPull(1.5f))
    }

    @Test
    fun wifiTile_hasTheNetworkAsItsTitle() {
        val text = tileText(tile("Wi-Fi", "Network", STATE_ACTIVE), isWifi = true)
        val connected = string(R.string.quick_settings_connected)
        assertThat(text).isEqualTo(HyperOsTileText("Network", connected))
    }

    @Test
    fun wifiTile_withoutNetwork_saysWhetherItIsOn() {
        assertThat(tileText(tile("Wi-Fi", "", STATE_ACTIVE), isWifi = true))
            .isEqualTo(HyperOsTileText("Wi-Fi", string(R.string.switch_bar_on)))
        assertThat(tileText(tile("Wi-Fi", "", STATE_INACTIVE), isWifi = true))
            .isEqualTo(HyperOsTileText("Wi-Fi", string(R.string.switch_bar_off)))
    }

    @Test
    fun mobileDataTile_keepsItsNameAndTheReasonItIsOff() {
        assertThat(tileText(tile("Mobile data", "Carrier", STATE_ACTIVE), isMobileData = true))
            .isEqualTo(HyperOsTileText("Mobile data", string(R.string.switch_bar_on)))
        assertThat(tileText(tile("Mobile data", "Airplane", STATE_INACTIVE), isMobileData = true))
            .isEqualTo(HyperOsTileText("Mobile data", "Airplane"))
    }

    private fun string(id: Int): String = context.getString(id)

    private fun tileText(
        state: TileUiState,
        isWifi: Boolean = false,
        isMobileData: Boolean = false,
    ): HyperOsTileText = hyperOsTileText(state, isWifi, isMobileData, context.resources)

    private fun tile(label: String, secondaryLabel: String, state: Int): TileUiState =
        TileUiState(
            label = label,
            secondaryLabel = secondaryLabel,
            visualState = state,
            handlesMainClick = true,
            handlesSettingsClick = true,
            handlesToggleClick = true,
            sideDrawable = null,
            accessibilityUiState =
                AccessibilityUiState(
                    contentDescription = label,
                    stateDescription = "",
                    accessibilityRole = Role.Button,
                    toggleableState = ToggleableState(state == STATE_ACTIVE),
                ),
        )

    @Test
    fun speakerWaves_followThirds() {
        val waves = ModularSliderIcons.HYPER_OS::waves
        assertThat(waves(0f)).containsExactly(0f, 0f, 0f).inOrder()
        assertThat(waves(.1f)).containsExactly(1f, 0f, 0f).inOrder()
        assertThat(waves(.34f)).containsExactly(1f, 1f, 0f).inOrder()
        assertThat(waves(.67f)).containsExactly(1f, 1f, 1f).inOrder()
    }
}
