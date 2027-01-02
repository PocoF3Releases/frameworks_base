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
        for (frame in ShadeFrame.entries) {
            for (isNight in listOf(false, true)) {
                for (isBlurred in listOf(false, true)) {
                    val backdrop = frame.backdrop(isBlurred, isNight)
                    val overWhite = ColorUtils.compositeColors(backdrop, WHITE_UNDER_SCRIM)
                    assertThat(ColorUtils.calculateContrast(Color.WHITE, overWhite))
                        .isAtLeast(4.5)
                }
            }
        }
    }

    @Test
    fun footerSpace_staysAboveTheNavigationBar() {
        for (frame in ShadeFrame.entries) {
            assertThat(frame.footerSpace(0f)).isAtLeast(frame.footerBottom.toFloat())
            assertThat(frame.footerSpace(48f)).isEqualTo(48f + ShadeFrame.FOOTER_ABOVE_BAR)
        }
    }

    private companion object {
        /** A white app under the scrim of the dark theme, which is black at 64 %. */
        const val WHITE_UNDER_SCRIM = 0xFF5C5C5C.toInt()
    }
}
