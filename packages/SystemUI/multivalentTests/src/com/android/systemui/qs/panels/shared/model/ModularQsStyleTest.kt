/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.shared.model

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class ModularQsStyleTest : SysuiTestCase() {
    @Test
    fun inDefaultOrder_putsTheTilesOfTheStyleFirst() {
        val tiles = listOf("cell", "wallet", "airplane", "alarm", "rotation")
        assertThat(ModularQsStyle.ONE_UI.inDefaultOrder(tiles))
            .containsExactly("rotation", "airplane", "cell", "wallet", "alarm")
            .inOrder()
    }

    @Test
    fun inDefaultOrder_styleWithoutAnOrder_changesNothing() {
        val tiles = listOf("rotation", "cell", "airplane")
        assertThat(ModularQsStyle.HYPER_OS.inDefaultOrder(tiles)).isEqualTo(tiles)
    }

    @Test
    fun isCoveredByControl_onlyWithACardForTheSame() {
        val controls = ModularQsStyle.HYPER_OS.controls
        assertThat(isCoveredByControl("remixmedia", controls)).isTrue()
        assertThat(isCoveredByControl("rrbrightness", controls)).isTrue()
        assertThat(isCoveredByControl("rrvolume", controls)).isTrue()
        // HyperOS has a round button for the sound mode.
        assertThat(isCoveredByControl("rrsound", controls)).isFalse()
        assertThat(isCoveredByControl("rrvolume", emptyList())).isFalse()
        assertThat(isCoveredByControl("flashlight", controls)).isFalse()
    }

    @Test
    fun colorOs_hasTheSoundModesBesideTheMobileData() {
        val controls = ModularQsStyle.COLOR_OS.controls
        val sound = controls.indexOf(AxQsControl.RINGER.id)
        assertThat(controls[sound + 1]).isEqualTo("cell")
        // The devices take its place without that tile.
        assertThat(ModularQsStyle.COLOR_OS.standIns)
            .containsEntry(AxQsControl.DEVICES.id, "cell")
    }

    @Test
    fun wideTilesOfOneUi_fillTheirRows() {
        val style = ModularQsStyle.ONE_UI
        val wide = listOf("cast", "dnd", QUICK_SHARE_TILE_SPEC, "controls")
        assertThat(style.controls).containsAtLeastElementsIn(wide)
        assertThat(wide.sumOf { style.spans.getValue(it).columns } % 4).isEqualTo(0)
        // The devices are only there without Quick Share.
        assertThat(style.standIns).containsEntry(AxQsControl.DEVICES.id, QUICK_SHARE_TILE_SPEC)
    }
}
