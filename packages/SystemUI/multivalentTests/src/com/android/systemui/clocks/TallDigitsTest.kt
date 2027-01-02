/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.clocks

import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class TallDigitsTest : SysuiTestCase() {
    private fun width(text: String) = TallDigits.width(text, width = 100f, line = 20f, gap = 10f)

    @Test
    fun aOneIsNarrower_andTheColonIsAsWideAsTheLine() {
        assertThat(width("")).isEqualTo(0f)
        assertThat(width("0")).isEqualTo(100f)
        assertThat(width("1")).isWithin(.01f).of(76f)
        assertThat(width("20:38")).isWithin(.01f).of(460f)
    }

    @Test
    fun digitsOfOtherScriptsAreTheSame() {
        assertThat(width("\u0662\u0660")).isEqualTo(width("20"))
    }

    @Test
    fun everyDigitStaysInItsPlace() {
        for (digit in "0123456789:") {
            val text = digit.toString()
            val bounds = RectF()
            TallDigits.shape(text, 100f, 400f, 20f, 10f, isRound = false)
                .computeBounds(bounds, true)
            assertThat(bounds.left).isAtLeast(-5f)
            assertThat(bounds.right).isAtMost(width(text) + 5f)
            assertThat(bounds.top).isAtLeast(-5f)
            assertThat(bounds.bottom).isAtMost(405f)
        }
    }
}
