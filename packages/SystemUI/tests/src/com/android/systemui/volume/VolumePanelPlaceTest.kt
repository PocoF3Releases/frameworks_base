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
    fun theStatusBarTakesAwayFromTheTop() {
        assertThat(volumePanelY(top = 500, inset = 100)).isEqualTo(400)
        assertThat(volumePanelY(top = 50, inset = 100)).isEqualTo(0)
    }

    @Test
    fun theBarOfOneUiIsAThirdFromTheTop() {
        assertThat(oneUiBarTop(screenHeight = 2400, barHeight = 400)).isEqualTo(680)
    }
}
