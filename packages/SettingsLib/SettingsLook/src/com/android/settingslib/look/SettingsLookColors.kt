/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.look

import android.R as AndroidR
import android.app.Activity
import android.content.res.Configuration
import android.content.res.loader.ResourcesLoader
import android.content.res.loader.ResourcesProvider
import android.graphics.Color
import android.os.Build
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.util.Log
import android.view.ContextThemeWrapper
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.annotation.RequiresApi
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.abs

/**
 * Gives all parts of a page the colors of a look. Buttons, chips, cards and search fields take
 * their colors from those that the system makes out of the wallpaper, directly or through other
 * names, in views as in Compose. So these are replaced, only in the resources of one activity.
 */
internal object SettingsLookColors {
    private const val TAG = "SettingsLookColors"

    /** To be called before [activity] has views. Without success it keeps the other colors. */
    fun install(activity: Activity, look: SettingsLook) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        try {
            activity.resources.addLoaders(loaderFor(rolesOf(activity, look)))
        } catch (e: IOException) {
            Log.w(TAG, "Keeping the colors of the wallpaper", e)
        } catch (e: ErrnoException) {
            Log.w(TAG, "Keeping the colors of the wallpaper", e)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun loaderFor(colors: Map<Int, Int>): ResourcesLoader {
        val table = ColorTable.create(colors)
        // The provider keeps what it needs of the file, which is only in memory.
        val file = Os.memfd_create("settings_look_colors", 0 /* flags */)
        try {
            FileOutputStream(file).write(table)
            val provider =
                ParcelFileDescriptor.dup(file).use { ResourcesProvider.loadFromTable(it, null) }
            return ResourcesLoader().apply { addProvider(provider) }
        } finally {
            Os.close(file)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun rolesOf(activity: Activity, look: SettingsLook): Map<Int, Int> {
        val light = Palette(activity.withNightMode(Configuration.UI_MODE_NIGHT_NO, look), false)
        val dark = Palette(activity.withNightMode(Configuration.UI_MODE_NIGHT_YES, look), true)
        return buildMap {
            // Graphs, chips and older parts use these directly, by how dark they are.
            for (palette in ACCENT_PALETTES) {
                palette.forEachIndexed { index, id -> put(id, tone(light.accent, TONES[index])) }
            }
            for (palette in NEUTRAL_PALETTES) {
                palette.forEachIndexed { index, id -> put(id, tone(Color.GRAY, TONES[index])) }
            }
            put(AndroidR.color.system_accent1_600, light.accent)
            put(AndroidR.color.system_accent1_200, dark.accent)

            put(AndroidR.color.system_primary_light, light.accent)
            put(AndroidR.color.system_on_primary_light, Color.WHITE)
            put(AndroidR.color.system_primary_container_light, light.accentContainer)
            put(AndroidR.color.system_on_primary_container_light, light.text)
            put(AndroidR.color.system_secondary_light, light.accent)
            put(AndroidR.color.system_on_secondary_light, Color.WHITE)
            put(AndroidR.color.system_secondary_container_light, light.raised)
            put(AndroidR.color.system_on_secondary_container_light, light.text)
            put(AndroidR.color.system_tertiary_light, light.accent)
            put(AndroidR.color.system_on_tertiary_light, Color.WHITE)
            put(AndroidR.color.system_tertiary_container_light, light.raised)
            put(AndroidR.color.system_on_tertiary_container_light, light.text)
            put(AndroidR.color.system_background_light, light.page)
            put(AndroidR.color.system_on_background_light, light.text)
            put(AndroidR.color.system_surface_light, light.page)
            put(AndroidR.color.system_surface_dim_light, light.page)
            put(AndroidR.color.system_surface_bright_light, light.card)
            put(AndroidR.color.system_surface_container_lowest_light, light.card)
            put(AndroidR.color.system_surface_container_low_light, light.card)
            put(AndroidR.color.system_surface_container_light, light.page)
            put(AndroidR.color.system_surface_container_high_light, light.dialog)
            put(AndroidR.color.system_surface_container_highest_light, light.raised)
            put(AndroidR.color.system_surface_variant_light, light.raised)
            put(AndroidR.color.system_on_surface_light, light.text)
            put(AndroidR.color.system_on_surface_variant_light, light.secondaryText)
            put(AndroidR.color.system_outline_light, light.outline)
            put(AndroidR.color.system_outline_variant_light, light.line)

            put(AndroidR.color.system_primary_dark, dark.accent)
            put(AndroidR.color.system_on_primary_dark, Color.WHITE)
            put(AndroidR.color.system_primary_container_dark, dark.accentContainer)
            put(AndroidR.color.system_on_primary_container_dark, dark.text)
            put(AndroidR.color.system_secondary_dark, dark.accent)
            put(AndroidR.color.system_on_secondary_dark, Color.WHITE)
            put(AndroidR.color.system_secondary_container_dark, dark.raised)
            put(AndroidR.color.system_on_secondary_container_dark, dark.text)
            put(AndroidR.color.system_tertiary_dark, dark.accent)
            put(AndroidR.color.system_on_tertiary_dark, Color.WHITE)
            put(AndroidR.color.system_tertiary_container_dark, dark.raised)
            put(AndroidR.color.system_on_tertiary_container_dark, dark.text)
            put(AndroidR.color.system_background_dark, dark.page)
            put(AndroidR.color.system_on_background_dark, dark.text)
            put(AndroidR.color.system_surface_dark, dark.page)
            put(AndroidR.color.system_surface_dim_dark, dark.page)
            put(AndroidR.color.system_surface_bright_dark, dark.card)
            put(AndroidR.color.system_surface_container_lowest_dark, dark.card)
            put(AndroidR.color.system_surface_container_low_dark, dark.card)
            put(AndroidR.color.system_surface_container_dark, dark.page)
            put(AndroidR.color.system_surface_container_high_dark, dark.dialog)
            put(AndroidR.color.system_surface_container_highest_dark, dark.raised)
            put(AndroidR.color.system_surface_variant_dark, dark.raised)
            put(AndroidR.color.system_on_surface_dark, dark.text)
            put(AndroidR.color.system_on_surface_variant_dark, dark.secondaryText)
            put(AndroidR.color.system_outline_dark, dark.outline)
            put(AndroidR.color.system_outline_variant_dark, dark.line)
        }
    }

    /** The colors of [look] in one theme, without the sizes. */
    private fun Activity.withNightMode(mode: Int, look: SettingsLook): ContextThemeWrapper {
        val configuration = Configuration(resources.configuration)
        configuration.uiMode =
            configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or mode
        return ContextThemeWrapper(
            baseContext.createConfigurationContext(configuration), look.grayOverlay)
    }

    private class Palette(private val context: ContextThemeWrapper, isDark: Boolean) {
        val text = if (isDark) 0xFFF2F2F2.toInt() else 0xFF0A0A0A.toInt()
        val page = of(R.attr.settingsLookPageColor)
        val card = of(R.attr.settingsLookCardColor)
        val dialog = of(R.attr.settingsLookDialogColor)
        val accent = of(R.attr.settingsLookAccentColor)
        val accentContainer = over(accent and 0xFFFFFF or 0x33000000, card)
        val secondaryText = over(of(R.attr.settingsLookSecondaryTextColor), card)
        val outline = over(of(R.attr.settingsLookArrowColor), card)
        val line = over(of(R.attr.settingsLookTrackColor), card)

        /** A button or field that lies on a card. */
        val raised = over(text and 0xFFFFFF or 0x1A000000, card)

        private fun of(@AttrRes attr: Int) = SettingsLook.colorOf(context, attr, Color.GRAY)
    }

    /** [color] as light as [lightness] says, from black at 0 to white at 1. Its own is 0.5. */
    @ColorInt
    internal fun tone(@ColorInt color: Int, lightness: Float): Int {
        val target = if (lightness < 0.5f) Color.BLACK else Color.WHITE
        val part = abs(lightness - 0.5f) * 2
        return over(target and 0xFFFFFF or ((part * 255).toInt() shl 24), color)
    }

    // The ten steps of a palette from 50 to 900, as the names of the colors count them.
    private val TONES = listOf(0.95f, 0.9f, 0.8f, 0.7f, 0.6f, 0.5f, 0.42f, 0.32f, 0.22f, 0.12f)

    private val ACCENT_PALETTES =
        listOf(
            listOf(
                AndroidR.color.system_accent1_50, AndroidR.color.system_accent1_100,
                AndroidR.color.system_accent1_200, AndroidR.color.system_accent1_300,
                AndroidR.color.system_accent1_400, AndroidR.color.system_accent1_500,
                AndroidR.color.system_accent1_600, AndroidR.color.system_accent1_700,
                AndroidR.color.system_accent1_800, AndroidR.color.system_accent1_900,
            ),
            listOf(
                AndroidR.color.system_accent2_50, AndroidR.color.system_accent2_100,
                AndroidR.color.system_accent2_200, AndroidR.color.system_accent2_300,
                AndroidR.color.system_accent2_400, AndroidR.color.system_accent2_500,
                AndroidR.color.system_accent2_600, AndroidR.color.system_accent2_700,
                AndroidR.color.system_accent2_800, AndroidR.color.system_accent2_900,
            ),
            listOf(
                AndroidR.color.system_accent3_50, AndroidR.color.system_accent3_100,
                AndroidR.color.system_accent3_200, AndroidR.color.system_accent3_300,
                AndroidR.color.system_accent3_400, AndroidR.color.system_accent3_500,
                AndroidR.color.system_accent3_600, AndroidR.color.system_accent3_700,
                AndroidR.color.system_accent3_800, AndroidR.color.system_accent3_900,
            ),
        )
    private val NEUTRAL_PALETTES =
        listOf(
            listOf(
                AndroidR.color.system_neutral1_50, AndroidR.color.system_neutral1_100,
                AndroidR.color.system_neutral1_200, AndroidR.color.system_neutral1_300,
                AndroidR.color.system_neutral1_400, AndroidR.color.system_neutral1_500,
                AndroidR.color.system_neutral1_600, AndroidR.color.system_neutral1_700,
                AndroidR.color.system_neutral1_800, AndroidR.color.system_neutral1_900,
            ),
            listOf(
                AndroidR.color.system_neutral2_50, AndroidR.color.system_neutral2_100,
                AndroidR.color.system_neutral2_200, AndroidR.color.system_neutral2_300,
                AndroidR.color.system_neutral2_400, AndroidR.color.system_neutral2_500,
                AndroidR.color.system_neutral2_600, AndroidR.color.system_neutral2_700,
                AndroidR.color.system_neutral2_800, AndroidR.color.system_neutral2_900,
            ),
        )

    /** What a see-through [color] looks like on [background]. */
    @ColorInt
    internal fun over(@ColorInt color: Int, @ColorInt background: Int): Int {
        val alpha = Color.alpha(color)
        fun mix(top: Int, bottom: Int) = (top * alpha + bottom * (255 - alpha)) / 255
        return Color.rgb(
            mix(Color.red(color), Color.red(background)),
            mix(Color.green(color), Color.green(background)),
            mix(Color.blue(color), Color.blue(background)),
        )
    }
}
