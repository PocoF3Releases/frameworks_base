/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.wallpaper

/** The glass that a picture is seen through. [value] is what the settings store. */
enum class GlassPattern(val value: Int) {
    NONE(0),
    /** Narrow upright ribs. */
    REEDED(1),
    /** The same with broad ribs. */
    WIDE(2),
    WAVES(3),
    GRID(4),
    /** Round drops. */
    LENS(5);

    companion object {
        fun of(value: Int) = entries.firstOrNull { it.value == value } ?: NONE
    }
}

/** What lies around a picture that is shown as a photo. [value] is what the settings store. */
enum class PhotoFrame(val value: Int) {
    NONE(0),
    LIGHT(1),
    DARK(2),
    /** A light tone of the picture itself. */
    PICTURE(3);

    companion object {
        fun of(value: Int) = entries.firstOrNull { it.value == value } ?: NONE
    }
}

/**
 * What is drawn into a picture that is set as the wallpaper, for the lock or for the home screen.
 * The numbers that belong to an effect are only different from their default while it is on, so two
 * equal objects also look the same.
 *
 * @param blur 0 for none, 1 for a light and 2 for a strong one
 * @param effect one of the effects of ImageWallpaper, or 0
 * @param dim how much darker it gets, in percent
 */
data class WallpaperEffects(
    val blur: Int = 0,
    val effect: Int = 0,
    val vignette: Int = DEFAULT_VIGNETTE,
    val pixelation: Int = DEFAULT_PIXELATION,
    val saturation: Int = DEFAULT_SATURATION,
    val posterize: Int = DEFAULT_POSTERIZE,
    val glass: GlassPattern = GlassPattern.NONE,
    val glassStrength: Int = DEFAULT_GLASS_STRENGTH,
    val frame: PhotoFrame = PhotoFrame.NONE,
    val dim: Int = 0,
) {
    /** Whether the picture itself changes. The dimming lies over it. */
    val changesPicture: Boolean
        get() =
            blur != 0 || effect != 0 || glass != GlassPattern.NONE || frame != PhotoFrame.NONE

    companion object {
        const val DEFAULT_VIGNETTE = 50
        const val DEFAULT_PIXELATION = 8
        const val DEFAULT_SATURATION = 100
        const val DEFAULT_POSTERIZE = 8
        const val DEFAULT_GLASS_STRENGTH = 35

        const val EFFECT_VIGNETTE = 3
        const val EFFECT_PIXELATION = 4
        const val EFFECT_SATURATION = 5
        const val EFFECT_POSTERIZE = 11

        /**
         * @param isDepthOn whether the subject of the wallpaper stands in front of the clock. It
         *   is cut out of the plain picture, so the lock screen has no glass and no frame then
         * @param get reads a secure setting, and gives null without one
         */
        fun read(
            isLockScreen: Boolean,
            isDepthOn: Boolean,
            get: (String) -> Int?,
        ): WallpaperEffects {
            val keys = WallpaperEffectKeys
            val effect = get(if (isLockScreen) keys.EFFECT_LOCK else keys.EFFECT_HOME) ?: 0
            val isPlain = isLockScreen && isDepthOn
            val glass =
                if (isPlain) GlassPattern.NONE
                else GlassPattern.of(get(if (isLockScreen) keys.GLASS_LOCK else keys.GLASS_HOME) ?: 0)
            fun ofEffect(type: Int, key: String, default: Int) =
                if (effect == type) get(key) ?: default else default
            return WallpaperEffects(
                blur = (get(if (isLockScreen) keys.BLUR_LOCK else keys.BLUR_HOME) ?: 0)
                    .coerceIn(0, 2),
                effect = effect,
                vignette = ofEffect(EFFECT_VIGNETTE, keys.VIGNETTE, DEFAULT_VIGNETTE),
                pixelation = ofEffect(EFFECT_PIXELATION, keys.PIXELATION, DEFAULT_PIXELATION),
                saturation = ofEffect(EFFECT_SATURATION, keys.SATURATION, DEFAULT_SATURATION),
                posterize = ofEffect(EFFECT_POSTERIZE, keys.POSTERIZE, DEFAULT_POSTERIZE),
                glass = glass,
                glassStrength =
                    if (glass == GlassPattern.NONE) DEFAULT_GLASS_STRENGTH
                    else (get(keys.GLASS_STRENGTH) ?: DEFAULT_GLASS_STRENGTH).coerceIn(0, 100),
                frame =
                    if (!isLockScreen || isPlain) PhotoFrame.NONE
                    else PhotoFrame.of(get(keys.FRAME_LOCK) ?: 0),
                dim = (get(if (isLockScreen) keys.DIM_LOCK else keys.DIM_HOME) ?: 0)
                    .coerceIn(0, 100),
            )
        }
    }
}

/** The secure settings of [WallpaperEffects]. Each user has their own. */
object WallpaperEffectKeys {
    const val BLUR_LOCK = "wallpaper_blur_lock"
    const val BLUR_HOME = "wallpaper_blur_home"
    const val EFFECT_LOCK = "wallpaper_effect_lock"
    const val EFFECT_HOME = "wallpaper_effect_home"
    const val GLASS_LOCK = "wallpaper_glass_lock"
    const val GLASS_HOME = "wallpaper_glass_home"
    const val DIM_LOCK = "wallpaper_dim_lock"
    const val DIM_HOME = "wallpaper_dim_home"
    const val FRAME_LOCK = "wallpaper_frame_lock"

    const val GLASS_STRENGTH = "wallpaper_glass_strength"
    const val VIGNETTE = "wallpaper_vignette"
    const val PIXELATION = "wallpaper_pixelation"
    const val SATURATION = "wallpaper_saturation"
    const val POSTERIZE = "wallpaper_posterize"

    /** 1 once the properties of this phone were read for the user. */
    const val STEP_DONE = "wallpaper_effects_step_done"

    /** A system setting, see WallpaperDepthUtils of SystemUI. */
    const val DEPTH_ENABLED = "depth_wallpaper_enabled"

    val ALL =
        listOf(
            BLUR_LOCK, BLUR_HOME, EFFECT_LOCK, EFFECT_HOME, GLASS_LOCK, GLASS_HOME, DIM_LOCK,
            DIM_HOME, FRAME_LOCK, GLASS_STRENGTH, VIGNETTE, PIXELATION, SATURATION, POSTERIZE,
        )

    /** The effects were properties, the same for all users and with a target for each of them. */
    const val OLD_PREFIX = "persist.sys.wallpaper."

    /**
     * The settings that show what the old properties did. [get] reads a property by its name after
     * [OLD_PREFIX]. What was off or had its default is left out.
     */
    fun fromProperties(get: (String) -> String?): Map<String, String> {
        fun number(name: String, default: Int) = get(name)?.toIntOrNull() ?: default

        val settings = LinkedHashMap<String, String>()
        fun put(target: Int, lock: String, home: String, value: Int) {
            if (value == 0) return
            if (target == ON_BOTH || target == ON_LOCK) settings[lock] = value.toString()
            if (target == ON_BOTH || target == ON_HOME) settings[home] = value.toString()
        }
        put(number("blur_enabled", 0), BLUR_LOCK, BLUR_HOME,
            if (number("blur_type", 0) == 1) 2 else 1)
        put(number("effect_target", 0), EFFECT_LOCK, EFFECT_HOME, number("effect_type", 0))
        put(number("dim_enabled", 0), DIM_LOCK, DIM_HOME, number("dim_level", 10))

        for ((name, key) in OLD_NUMBERS) {
            get(name)?.toIntOrNull()?.let { settings[key] = it.toString() }
        }
        return settings
    }

    private const val ON_BOTH = 1
    private const val ON_LOCK = 2
    private const val ON_HOME = 3

    private val OLD_NUMBERS =
        mapOf(
            "vignette_intensity" to VIGNETTE,
            "pixelation_size" to PIXELATION,
            "saturation_level" to SATURATION,
            "posterize_levels" to POSTERIZE,
        )
}
