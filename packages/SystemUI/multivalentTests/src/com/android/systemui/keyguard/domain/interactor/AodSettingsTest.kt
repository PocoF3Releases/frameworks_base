/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.domain.interactor

import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.kosmos.Kosmos
import com.android.systemui.kosmos.collectLastValue
import com.android.systemui.kosmos.runCurrent
import com.android.systemui.kosmos.runTest
import com.android.systemui.kosmos.useUnconfinedTestDispatcher
import com.android.systemui.testKosmos
import com.android.systemui.user.data.repository.userRepository
import com.android.systemui.util.settings.fakeSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class AodSettingsTest : SysuiTestCase() {

    private val kosmos = testKosmos().useUnconfinedTestDispatcher()
    private val Kosmos.underTest by Kosmos.Fixture { aodSettings }

    @Test
    fun wallpaperDim_isOfAndroidUntilChosen() =
        kosmos.runTest {
            val dim by collectLastValue(underTest.wallpaperDim)
            assertThat(dim).isNull()

            put(AodSettings.WALLPAPER_DIM, 80)
            assertThat(dim).isEqualTo(0.8f)

            put(AodSettings.WALLPAPER_DIM, AodSettings.WALLPAPER_DIM_AUTO)
            assertThat(dim).isNull()
        }

    @Test
    fun wallpaperDim_isNeverBrighterThanAndroidOrBlack() {
        assertThat(AodSettings.wallpaperDimOf(5)).isEqualTo(0.4f)
        assertThat(AodSettings.wallpaperDimOf(100)).isEqualTo(0.95f)
    }

    @Test
    fun clockSize_isNeverLargerThanOnTheLockScreen() {
        assertThat(AodSettings.clockScaleOf(100)).isEqualTo(1f)
        assertThat(AodSettings.clockScaleOf(300)).isEqualTo(1f)
        assertThat(AodSettings.clockScaleOf(0)).isEqualTo(0.5f)
    }

    @Test
    fun music_needsALockScreenThatShowsIt() =
        kosmos.runTest {
            val isShown by collectLastValue(underTest.isMusicShown)
            put(AodSettings.SHOW_MUSIC, 1)
            // Private content is hidden by default.
            assertThat(isShown).isFalse()

            put(Settings.Secure.LOCK_SCREEN_ALLOW_PRIVATE_NOTIFICATIONS, 1)
            assertThat(isShown).isTrue()

            put(Settings.Secure.MEDIA_CONTROLS_LOCK_SCREEN, 0)
            assertThat(isShown).isFalse()
        }

    @Test
    fun choiceOfAnotherUser_changesNothing() =
        kosmos.runTest {
            val dim by collectLastValue(underTest.wallpaperDim)

            fakeSettings.putIntForUser(AodSettings.WALLPAPER_DIM, 80, currentUser + 1)
            runCurrent()

            assertThat(dim).isNull()
        }

    private val Kosmos.currentUser
        get() = userRepository.getSelectedUserInfo().id

    private fun Kosmos.put(name: String, value: Int) {
        fakeSettings.putIntForUser(name, value, currentUser)
        runCurrent()
    }
}
