/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.wallpaper

import android.graphics.RectF
import android.util.Size
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WallpaperEffectsTest {
    private val settings = mutableMapOf<String, Int>()

    private fun lock(isDepthOn: Boolean = false) =
        WallpaperEffects.read(isLockScreen = true, isDepthOn, settings::get)

    private fun home(isDepthOn: Boolean = false) =
        WallpaperEffects.read(isLockScreen = false, isDepthOn, settings::get)

    private fun convert(vararg old: Pair<String, String>) =
        WallpaperEffectKeys.fromProperties(mapOf(*old)::get)

    @Test
    fun nothingSet_drawsNothing() {
        assertThat(lock()).isEqualTo(WallpaperEffects())
        assertThat(home()).isEqualTo(WallpaperEffects())
        assertThat(lock().changesPicture).isFalse()
    }

    @Test
    fun eachScreenHasItsOwnGlass() {
        settings[WallpaperEffectKeys.GLASS_LOCK] = 1
        assertThat(lock().glass).isEqualTo(GlassPattern.REEDED)
        assertThat(home().glass).isEqualTo(GlassPattern.NONE)

        settings[WallpaperEffectKeys.GLASS_HOME] = 5
        assertThat(home().glass).isEqualTo(GlassPattern.LENS)
    }

    @Test
    fun depth_leavesOnlyTheLockScreenWithoutGlassAndFrame() {
        settings[WallpaperEffectKeys.GLASS_LOCK] = 2
        settings[WallpaperEffectKeys.GLASS_HOME] = 2
        settings[WallpaperEffectKeys.FRAME_LOCK] = 1
        assertThat(lock().glass).isEqualTo(GlassPattern.WIDE)
        assertThat(lock().frame).isEqualTo(PhotoFrame.LIGHT)

        assertThat(lock(isDepthOn = true)).isEqualTo(WallpaperEffects())
        assertThat(home(isDepthOn = true).glass).isEqualTo(GlassPattern.WIDE)
    }

    @Test
    fun numberOfAnEffectThatIsOff_changesNothing() {
        settings[WallpaperEffectKeys.GLASS_STRENGTH] = 90
        settings[WallpaperEffectKeys.VIGNETTE] = 90
        assertThat(lock()).isEqualTo(WallpaperEffects())

        settings[WallpaperEffectKeys.GLASS_LOCK] = 3
        assertThat(lock().glassStrength).isEqualTo(90)
    }

    @Test
    fun valueFromALaterVersion_isNone() {
        settings[WallpaperEffectKeys.GLASS_LOCK] = 99
        assertThat(lock()).isEqualTo(WallpaperEffects())
    }

    @Test
    fun oldProperties_nothingSet() {
        assertThat(convert()).isEmpty()
        assertThat(convert("blur_enabled" to "0", "blur_type" to "1", "dim_level" to "40")).isEmpty()
    }

    @Test
    fun oldProperties_targetChoosesTheScreen() {
        assertThat(convert("blur_enabled" to "1", "blur_type" to "1"))
            .containsExactly(
                WallpaperEffectKeys.BLUR_LOCK, "2", WallpaperEffectKeys.BLUR_HOME, "2")
        assertThat(convert("effect_type" to "8", "effect_target" to "2"))
            .containsExactly(WallpaperEffectKeys.EFFECT_LOCK, "8")
        assertThat(convert("dim_enabled" to "3"))
            .containsExactly(WallpaperEffectKeys.DIM_HOME, "10")
    }

    /** ImageWallpaper drew no effect then, whatever the page showed. */
    @Test
    fun oldProperties_effectWithoutATarget_staysOff() {
        assertThat(convert("effect_type" to "6")).isEmpty()
    }

    @Test
    fun oldProperties_numbersAreKept() {
        assertThat(
                convert("effect_type" to "3", "effect_target" to "1", "vignette_intensity" to "70"))
            .containsExactly(
                WallpaperEffectKeys.EFFECT_LOCK, "3",
                WallpaperEffectKeys.EFFECT_HOME, "3",
                WallpaperEffectKeys.VIGNETTE, "70",
            )
    }

    @Test
    fun largePicture_getsNotLargerThanTheScreenNeeds() {
        val screen = Size(1000, 2000)
        assertThat(WallpaperGlass.sizeFor(3000, 4000, screen)).isEqualTo(Size(1500, 2000))
        assertThat(WallpaperGlass.sizeFor(500, 1000, screen)).isEqualTo(Size(500, 1000))
    }

    @Test
    fun photo_hasTheSamePlaceWithAndWithoutZoom() {
        val shown = RectF(0f, 0f, 1000f, 2000f)
        val plain = WallpaperFrame.photoIn(shown, zoom = 1f)
        val zoomed = WallpaperFrame.photoIn(shown, zoom = 1.1f)

        assertThat(500 + (zoomed.left - 500) * 1.1f).isWithin(.1f).of(plain.left)
        assertThat(1000 + (zoomed.top - 1000) * 1.1f).isWithin(.1f).of(plain.top)
    }

    @Test
    fun widePicture_showsItsStart() {
        val size = Size(1500, 2000)
        val screen = Size(1000, 2000)
        assertThat(WallpaperFrame.shownPart(size, screen, isRtl = false).left).isEqualTo(0f)
        assertThat(WallpaperFrame.shownPart(size, screen, isRtl = true).left).isEqualTo(500f)
    }
}
