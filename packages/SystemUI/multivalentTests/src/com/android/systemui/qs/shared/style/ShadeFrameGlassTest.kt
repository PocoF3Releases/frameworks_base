/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.shared.style

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.systemui.SysuiTestCase
import com.android.systemui.scene.shared.model.Overlays
import com.android.systemui.scene.shared.model.Scenes
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class ShadeFrameGlassTest : SysuiTestCase() {
    private var panel: ColorOsPanelGlass.Panel? = null

    @After
    fun tearDown() {
        ShadeFrameGlass.contents.values.flatten().forEach(ShadeFrameGlass::remove)
        panel?.let(ColorOsPanelGlass::detach)
    }

    private fun attach(panel: ColorOsPanelGlass.Panel) {
        this.panel = panel
        ColorOsPanelGlass.attach(panel)
    }

    @Test
    fun contents_areGroupedByMaterial() {
        val hyperOs = BackgroundBlurDrawable.MATERIAL_HYPER_OS_PANEL
        val oneUi = BackgroundBlurDrawable.MATERIAL_ONE_UI_PANEL
        ShadeFrameGlass.put(Overlays.QuickSettingsShade, hyperOs)
        ShadeFrameGlass.put(Scenes.QuickSettings, hyperOs)
        ShadeFrameGlass.put(Overlays.NotificationsShade, oneUi)

        assertThat(ShadeFrameGlass.contents)
            .containsExactly(
                hyperOs,
                setOf(Overlays.QuickSettingsShade, Scenes.QuickSettings),
                oneUi,
                setOf(Overlays.NotificationsShade),
            )
        assertThat(ShadeFrameGlass.isBehind(Scenes.Shade)).isFalse()

        ShadeFrameGlass.remove(Overlays.NotificationsShade)
        assertThat(ShadeFrameGlass.contents.keys).containsExactly(hyperOs)
    }

    @Test
    fun panel_ofHyperOs_hasOneGlassForTilesAndCards() {
        attach(ColorOsPanelGlass.Panel(isDark = true, visibility = { 1f }, isHyperOs = true))

        val glass = BackgroundBlurDrawable.MATERIAL_HYPER_OS_GLASS
        assertThat(ColorOsPanelGlass.tileMaterial).isEqualTo(glass)
        assertThat(ColorOsPanelGlass.cardMaterial).isEqualTo(glass)
        assertThat(ColorOsPanelGlass.blurRadius(1f)).isEqualTo(ColorOsPanelGlass.hyperOsRadius)
    }

    @Test
    fun panel_ofColorOs_keepsItsOwn() {
        attach(ColorOsPanelGlass.Panel(isDark = true, visibility = { 1f }))

        assertThat(ColorOsPanelGlass.hyperOsRadius).isNull()
        assertThat(ColorOsPanelGlass.tileMaterial)
            .isEqualTo(BackgroundBlurDrawable.MATERIAL_TILE_DARK)
        assertThat(ColorOsPanelGlass.cardMaterial)
            .isEqualTo(BackgroundBlurDrawable.MATERIAL_SHADE_CARD_DARK)
    }
}
