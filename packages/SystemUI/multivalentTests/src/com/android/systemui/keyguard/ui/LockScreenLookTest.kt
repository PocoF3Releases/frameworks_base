/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.keyguard.ui.LockScreenLook.LockIconPlace
import com.android.systemui.style.SystemStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class LockScreenLookTest : SysuiTestCase() {
    private fun centerY(place: LockIconPlace) =
        place.centerY(statusBar = 80, screenHeight = 2000, density = 2f)

    @Test
    fun theStockLockScreenHasNoLook() {
        assertThat(LockScreenLook.of(SystemStyle.STOCK)).isNull()
    }

    @Test
    fun colorOsHasTheLockBelowTheStatusBar() {
        assertThat(centerY(LockScreenLook.COLOR_OS.lockIcon)).isEqualTo(112)
    }

    @Test
    fun oneUiHasTheLockAtAPartOfTheHeight() {
        assertThat(centerY(LockScreenLook.ONE_UI.lockIcon)).isEqualTo(124)
    }

    @Test
    fun theHiddenLockOfHyperOsStaysAtTheLowerEnd() {
        assertThat(LockScreenLook.HYPER_OS.lockIcon).isEqualTo(LockIconPlace.NONE)
        assertThat(centerY(LockIconPlace.NONE)).isEqualTo(1916)
    }
}
