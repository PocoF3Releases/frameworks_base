/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.wallpapers

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.settingslib.wallpaper.GlassPattern
import com.android.settingslib.wallpaper.LockWallpaperCopy
import com.android.settingslib.wallpaper.LockWallpaperCopy.Step
import com.android.settingslib.wallpaper.WallpaperEffectKeys
import com.android.settingslib.wallpaper.WallpaperEffects
import com.android.systemui.SysuiTestCase
import com.android.systemui.util.settings.FakeSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class WallpaperEffectStoreTest : SysuiTestCase() {
    private val secureSettings = FakeSettings()
    private val systemSettings = FakeSettings()
    private val underTest = WallpaperEffectStore(secureSettings, systemSettings)

    private val oldGrayscale = mapOf("effect_type" to "8", "effect_target" to "1")

    private fun effect(user: Int) =
        secureSettings.getStringForUser(WallpaperEffectKeys.EFFECT_LOCK, user)

    @Test
    fun nothingSet_drawsNothing() {
        underTest.takeOldProperties(USER) { null }
        assertThat(underTest.read(USER, isLockScreen = true)).isEqualTo(WallpaperEffects())
        assertThat(underTest.read(USER, isLockScreen = false)).isEqualTo(WallpaperEffects())
    }

    @Test
    fun oldProperties_areTakenOnceForEachUser() {
        underTest.takeOldProperties(USER, oldGrayscale::get)
        assertThat(effect(USER)).isEqualTo("8")
        assertThat(effect(OTHER_USER)).isNull()

        secureSettings.putStringForUser(WallpaperEffectKeys.EFFECT_LOCK, null, USER)
        underTest.takeOldProperties(USER, oldGrayscale::get)
        assertThat(effect(USER)).isNull()

        underTest.takeOldProperties(OTHER_USER, oldGrayscale::get)
        assertThat(effect(OTHER_USER)).isEqualTo("8")
    }

    @Test
    fun oldProperties_doNotReplaceAChoice() {
        secureSettings.putStringForUser(WallpaperEffectKeys.EFFECT_LOCK, "6", USER)
        underTest.takeOldProperties(USER, oldGrayscale::get)
        assertThat(effect(USER)).isEqualTo("6")
    }

    @Test
    fun depth_takesTheGlassOffTheLockScreenOfThatUser() {
        for (user in listOf(USER, OTHER_USER)) {
            underTest.takeOldProperties(user) { null }
            secureSettings.putIntForUser(WallpaperEffectKeys.GLASS_LOCK, 1, user)
        }
        systemSettings.putIntForUser(WallpaperEffectKeys.DEPTH_ENABLED, 1, USER)

        assertThat(underTest.read(USER, isLockScreen = true).glass).isEqualTo(GlassPattern.NONE)
        assertThat(underTest.read(OTHER_USER, isLockScreen = true).glass)
            .isEqualTo(GlassPattern.REEDED)
    }

    @Test
    fun copy_isMadeAndTakenBackForEachUser() {
        secureSettings.putIntForUser(WallpaperEffectKeys.GLASS_LOCK, 1, USER)
        assertThat(copyStep(USER, lockId = -1)).isEqualTo(Step.COPY)
        assertThat(copyStep(OTHER_USER, lockId = -1)).isEqualTo(Step.NONE)

        underTest.storeCopy(USER, LockWallpaperCopy(lockId = 3, homeId = 2))
        assertThat(copyStep(USER, lockId = 3)).isEqualTo(Step.NONE)

        secureSettings.putStringForUser(WallpaperEffectKeys.GLASS_LOCK, null, USER)
        assertThat(copyStep(USER, lockId = 3)).isEqualTo(Step.TAKE_BACK)
        assertThat(copyStep(USER, lockId = 4)).isEqualTo(Step.NONE)
    }

    private fun copyStep(user: Int, lockId: Int) =
        underTest.nextCopyStep(user, lockId, homeId = 2, isHomeLive = false)

    private companion object {
        const val USER = 0
        const val OTHER_USER = 10
    }
}
