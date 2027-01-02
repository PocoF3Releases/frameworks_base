/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class VolumePanelPlaceTest : SysuiTestCase() {
    @Test
    fun theBarOfOneUiIsAThirdFromTheTop() {
        assertThat(oneUiBarTop(screenHeight = 2400, barHeight = 400)).isEqualTo(680)
    }

    @Test
    fun theSpaceBesideAllPillsIsTheSame() {
        assertThat(pillGap(width = 330, pillWidth = 52, count = 5)).isEqualTo(11)
        assertThat(pillGap(width = 330, pillWidth = 52, count = 4)).isEqualTo(24)
    }

    @Test
    fun manyPillsHaveNoSpace() {
        assertThat(pillGap(width = 330, pillWidth = 52, count = 8)).isEqualTo(0)
    }
}
