/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.wallpaper

import com.android.settingslib.wallpaper.LockWallpaperCopy.Step
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LockWallpaperCopyTest {
    private val settings = mutableMapOf<String, Int>()
    private val copy = LockWallpaperCopy(lockId = COPY_ID, homeId = HOME_ID)

    private fun step(
        lockId: Int = NO_ID,
        homeId: Int = HOME_ID,
        copy: LockWallpaperCopy? = null,
        isHomeLive: Boolean = false,
        isDepthOn: Boolean = false,
    ) = LockWallpaperCopy.nextStep(lockId, homeId, copy, isHomeLive, isDepthOn, settings::get)

    @Test
    fun screensThatLookTheSame_shareTheirWallpaper() {
        assertThat(step()).isEqualTo(Step.NONE)

        settings[WallpaperEffectKeys.GLASS_LOCK] = 1
        settings[WallpaperEffectKeys.GLASS_HOME] = 1
        assertThat(step()).isEqualTo(Step.NONE)
    }

    @Test
    fun effectOnOneScreen_needsACopy() {
        val keys = WallpaperEffectKeys
        for (key in listOf(keys.GLASS_LOCK, keys.GLASS_HOME, keys.FRAME_LOCK, keys.BLUR_LOCK,
            keys.BLUR_HOME, keys.EFFECT_LOCK, keys.EFFECT_HOME, keys.DIM_LOCK, keys.DIM_HOME)) {
            settings.clear()
            settings[key] = 1
            assertThat(step()).isEqualTo(Step.COPY)
        }
    }

    @Test
    fun liveWallpaper_isLeftAlone() {
        settings[WallpaperEffectKeys.GLASS_LOCK] = 1
        assertThat(step(isHomeLive = true)).isEqualTo(Step.NONE)
    }

    @Test
    fun copy_staysWhileTheScreensDiffer_andGoesAfterwards() {
        settings[WallpaperEffectKeys.GLASS_LOCK] = 1
        assertThat(step(COPY_ID, copy = copy)).isEqualTo(Step.NONE)

        settings.clear()
        assertThat(step(COPY_ID, copy = copy)).isEqualTo(Step.TAKE_BACK)
    }

    @Test
    fun wallpaperOfTheUser_isNeverTakenBack() {
        assertThat(step(lockId = 5)).isEqualTo(Step.NONE)
        // Another one for the lock screen, or for the home screen, which leaves the copy its only one
        assertThat(step(lockId = 5, copy = copy)).isEqualTo(Step.NONE)
        assertThat(step(COPY_ID, homeId = 6, copy = copy)).isEqualTo(Step.NONE)
    }

    @Test
    fun newWallpaperForBothScreens_isCopiedAgain() {
        settings[WallpaperEffectKeys.GLASS_LOCK] = 1
        assertThat(step(homeId = 6, copy = copy)).isEqualTo(Step.COPY)
    }

    @Test
    fun depth_keepsTheWallpaperThatItsSubjectIsFrom() {
        settings[WallpaperEffectKeys.GLASS_HOME] = 1
        assertThat(step(isDepthOn = true)).isEqualTo(Step.NONE)
        settings.clear()
        assertThat(step(COPY_ID, copy = copy, isDepthOn = true)).isEqualTo(Step.NONE)
    }

    @Test
    fun setting_isReadBack() {
        assertThat(LockWallpaperCopy.parse(copy.toString())).isEqualTo(copy)
        assertThat(LockWallpaperCopy.parse(null)).isNull()
        assertThat(LockWallpaperCopy.parse("7")).isNull()
    }

    private companion object {
        const val NO_ID = -1
        const val HOME_ID = 2
        const val COPY_ID = 3
    }
}
