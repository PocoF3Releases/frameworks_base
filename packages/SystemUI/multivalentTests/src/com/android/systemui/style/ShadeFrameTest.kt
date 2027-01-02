/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.style

import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.internal.graphics.ColorUtils
import com.android.systemui.SysuiTestCase
import com.android.systemui.qs.panels.shared.model.ModularQsStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class ShadeFrameTest : SysuiTestCase() {
    @Test
    fun of_everyStyleButTheStockOne_hasAFrame() {
        assertThat(ShadeFrame.of(SystemStyle.STOCK)).isNull()
        for (style in SystemStyle.entries - SystemStyle.STOCK) {
            assertThat(ShadeFrame.of(style)?.style).isEqualTo(style)
        }
    }

    @Test
    fun of_panelOfQuickSettings_hasTheFrameOfItsSystem() {
        assertThat(ShadeFrame.of(ModularQsStyle.COLOR_OS)).isEqualTo(ShadeFrame.COLOR_OS)
        assertThat(ShadeFrame.of(ModularQsStyle.ONE_UI)).isEqualTo(ShadeFrame.ONE_UI)
        assertThat(ShadeFrame.of(ModularQsStyle.HYPER_OS)).isEqualTo(ShadeFrame.HYPER_OS)
        assertThat(ShadeFrame.of(ModularQsStyle.NOTHING_OS)).isNull()
        assertThat(ShadeFrame.of(ModularQsStyle.fromSetting(0))).isNull()
    }

    @Test
    fun backdrop_withoutBlur_coversTheScreen() {
        for (frame in ShadeFrame.entries) {
            for (isNight in listOf(false, true)) {
                val color = frame.backdrop(isBlurred = false, isNight)
                assertThat(Color.alpha(color)).isEqualTo(255)
            }
        }
    }

    @Test
    fun backdrop_keepsWhiteTextReadable() {
        // The one of One UI lets as much light through as there, and its texts have a shadow.
        for (frame in ShadeFrame.entries - ShadeFrame.ONE_UI) {
            for (isNight in listOf(false, true)) {
                for (isBlurred in listOf(false, true)) {
                    val backdrop = frame.backdrop(isBlurred, isNight)
                    val white = if (frame.hasScrim) WHITE_UNDER_SCRIM else Color.WHITE
                    val overWhite = ColorUtils.compositeColors(backdrop, white)
                    assertThat(ColorUtils.calculateContrast(Color.WHITE, overWhite))
                        .isAtLeast(4.5)
                }
            }
        }
    }

    @Test
    fun backdropOfOneUi_bringsTheBlurIntoItsRange() {
        fun range(isNight: Boolean): List<Int> {
            val backdrop = ShadeFrame.ONE_UI.backdrop(isBlurred = true, isNight)
            return listOf(Color.BLACK, Color.WHITE).map {
                Color.red(ColorUtils.compositeColors(backdrop, it))
            }
        }
        val night = range(isNight = true)
        assertThat(night[0]).isIn(33..35)
        assertThat(night[1]).isIn(174..176)
        val light = range(isNight = false)
        assertThat(light[0]).isIn(39..41)
        assertThat(light[1]).isIn(205..207)
    }

    @Test
    fun panelTop_putsTheFirstRowAtItsPlace() {
        // The middle of a row of 44 is 49 below that of the status bar.
        assertThat(ShadeFrame.ONE_UI.panelTop(40f) + 40f + 22f).isEqualTo(20f + 49f)
        assertThat(ShadeFrame.COLOR_OS.panelTop(30f) + 30f).isEqualTo(38.5f)
        for (frame in ShadeFrame.entries) assertThat(frame.panelTop(80f)).isAtLeast(0f)
    }

    @Test
    fun footerSpace_staysAboveTheNavigationBar() {
        for (frame in ShadeFrame.entries) {
            // The handle for gestures leaves the footer where it is.
            for (bar in listOf(0f, 24f)) {
                assertThat(frame.footerSpace(bar)).isEqualTo(frame.footerBottom.toFloat())
            }
            assertThat(frame.footerSpace(48f)).isEqualTo(48f + ShadeFrame.FOOTER_ABOVE_BAR)
        }
    }

    private companion object {
        /** A white app under the scrim of the dark theme, which is black at 64 %. */
        const val WHITE_UNDER_SCRIM = 0xFF5C5C5C.toInt()
    }
}
