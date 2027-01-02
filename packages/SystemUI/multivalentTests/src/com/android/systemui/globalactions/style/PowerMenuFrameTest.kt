/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions.style

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class PowerMenuFrameTest : SysuiTestCase() {
    private fun middle(top: Int, bottom: Int, middle: Int) =
        powerMenuMiddle(
            height = 900,
            insetTop = 60,
            insetBottom = 40,
            top = top,
            bottom = bottom,
            middle = middle,
        )

    @Test
    fun isInTheMiddleOfTheScreen_whateverIsAboveAndBelow() {
        // The screen has 1000 pixels, so this is from 300 to 700, and the area begins at 60.
        assertThat(middle(top = 0, bottom = 0, middle = 400)).isEqualTo(240)
        assertThat(middle(top = 100, bottom = 200, middle = 400)).isEqualTo(240)
    }

    @Test
    fun givesWay_soThatItCoversNothing() {
        assertThat(middle(top = 0, bottom = 300, middle = 400)).isEqualTo(200)
        assertThat(middle(top = 300, bottom = 0, middle = 400)).isEqualTo(300)
    }

    @Test
    fun withoutRoom_theTopWins() {
        assertThat(middle(top = 300, bottom = 400, middle = 400)).isEqualTo(300)
    }

    @Test
    fun theOtherSideFades_beforeTheKnobArrives() {
        assertThat(otherSideAlpha(0f)).isEqualTo(1f)
        assertThat(otherSideAlpha(1f)).isEqualTo(0f)
    }

    @Test
    fun theDotNextToTheKnobLightsUpFirst() {
        assertThat(powerSliderDotAlpha(.36f, 0)).isWithin(.001f).of(1f)
        assertThat(powerSliderDotAlpha(.61f, 1)).isWithin(.001f).of(1f)
        assertThat(powerSliderDotAlpha(.86f, 2)).isWithin(.001f).of(1f)
        assertThat(powerSliderDotAlpha(0f, 0)).isWithin(.001f).of(0f)
    }
}
