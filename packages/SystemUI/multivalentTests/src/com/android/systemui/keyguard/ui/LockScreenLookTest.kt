/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.ui

import android.content.res.Configuration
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
    fun onItsSideAndOnALargeScreen_thePlacesAreThoseOfAosp() {
        assertThat(LockScreenLook.hasRoom(Configuration.ORIENTATION_PORTRAIT, 393)).isTrue()
        assertThat(LockScreenLook.hasRoom(Configuration.ORIENTATION_LANDSCAPE, 393)).isFalse()
        assertThat(LockScreenLook.hasRoom(Configuration.ORIENTATION_PORTRAIT, 600)).isFalse()
    }

    @Test
    fun onlyThePhonesOfHyperOsHaveNoHandle() {
        assertThat(LockScreenLook.hasHandle(SystemStyle.HYPER_OS, 393)).isFalse()
        assertThat(LockScreenLook.hasHandle(SystemStyle.HYPER_OS, 600)).isTrue()
        assertThat(LockScreenLook.hasHandle(SystemStyle.COLOR_OS, 393)).isTrue()
        assertThat(LockScreenLook.hasHandle(SystemStyle.STOCK, 393)).isTrue()
    }

    @Test
    fun theHiddenLockOfHyperOsStaysAtTheLowerEnd() {
        assertThat(LockScreenLook.HYPER_OS.lockIcon).isEqualTo(LockIconPlace.NONE)
        assertThat(centerY(LockIconPlace.NONE)).isEqualTo(1916)
    }
}
