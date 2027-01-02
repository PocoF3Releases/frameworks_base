/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.clocks

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class ClockPatternTest : SysuiTestCase() {

    @Test
    fun linesWithADate() {
        for (pattern in listOf("EEE, MMM d", "EEEE", "M/d", "yyyy", "a - EEE, MMM d", "d 'th'")) {
            assertWithMessage(pattern).that(ClockPattern.isDate(pattern)).isTrue()
        }
    }

    @Test
    fun linesThatStay() {
        for (pattern in listOf("hh:mm", "HH", "mm", "ss", "a", "hh : mm | MMM dd", " ", "'day'", "")) {
            assertWithMessage(pattern).that(ClockPattern.isDate(pattern)).isFalse()
        }
        assertWithMessage("none").that(ClockPattern.isDate(null)).isFalse()
    }
}
