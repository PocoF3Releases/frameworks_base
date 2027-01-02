/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.look

import android.app.Activity
import android.content.Context
import android.content.res.Resources
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.annotation.StyleRes

/**
 * How the lists of Settings are drawn. The values are those of the system style, see
 * com.android.systemui.style.SystemStyle. [overlay] has the sizes and [grayOverlay] the colors of
 * that system, which replace those of the wallpaper. HyperOS has the font of our system. The dialogs
 * can have another look than the pages, and [dialogOverlay] has their sizes.
 */
enum class SettingsLook(
    val value: Int,
    @StyleRes internal val overlay: Int,
    @StyleRes internal val grayOverlay: Int,
    @StyleRes internal val dialogOverlay: Int,
    @StyleRes internal val fontOverlay: Int = 0,
    internal val font: String = "",
) {
    /** The look of AOSP. Its theme has none of the attributes of a look. */
    STOCK(0, 0, 0, 0),
    COLOR_OS(
        2,
        R.style.ThemeOverlay_SettingsLook_ColorOs,
        R.style.ThemeOverlay_SettingsLook_ColorOs_Gray,
        R.style.ThemeOverlay_SettingsLook_Dialog_ColorOs,
        R.style.ThemeOverlay_SettingsLook_ColorOs_Font,
        "google-sans-flex",
    ),
    ONE_UI(
        7,
        R.style.ThemeOverlay_SettingsLook_OneUi,
        R.style.ThemeOverlay_SettingsLook_OneUi_Gray,
        R.style.ThemeOverlay_SettingsLook_Dialog_OneUi,
        R.style.ThemeOverlay_SettingsLook_OneUi_Font,
        "oneuisans",
    ),
    HYPER_OS(
        8,
        R.style.ThemeOverlay_SettingsLook_HyperOs,
        R.style.ThemeOverlay_SettingsLook_HyperOs_Gray,
        R.style.ThemeOverlay_SettingsLook_Dialog_HyperOs,
    );

    companion object {
        /** The look, a secure setting of each user. */
        const val SETTING = "settings_look"

        /** Whether a look has its own colors, a secure setting of each user. Missing means it has. */
        const val SETTING_GRAY = "settings_look_gray"

        /** The look of the dialogs of the whole system, a secure setting of each user. */
        const val SETTING_DIALOGS = "dialog_style"

        /** The value of both looks that follows the style of the whole system. */
        const val FOLLOW = -1

        /** The look that the theme of [context] has. */
        @JvmStatic
        fun of(context: Context): SettingsLook = of(context, R.attr.settingsLook)

        /** The look that the dialogs of [context] have. */
        @JvmStatic
        fun ofDialogs(context: Context): SettingsLook = of(context, R.attr.settingsLookDialog)

        private fun of(context: Context, @AttrRes attr: Int): SettingsLook {
            val value = TypedValue()
            if (!context.theme.resolveAttribute(attr, value, true)) return STOCK
            return of(value.data)
        }

        /** An unknown value is [STOCK]. */
        fun of(value: Int): SettingsLook = entries.firstOrNull { it.value == value } ?: STOCK

        /** A size of the look in pixels, or [default] in a theme with the stock look. */
        @JvmStatic
        fun sizeOf(context: Context, @AttrRes attr: Int, default: Int): Int {
            val value = TypedValue()
            if (!context.theme.resolveAttribute(attr, value, true)) return default
            return TypedValue.complexToDimensionPixelSize(
                value.data, context.resources.displayMetrics)
        }

        /** Whether the look has what [attr] says. Never with the stock look. */
        @JvmStatic
        fun has(context: Context, @AttrRes attr: Int): Boolean {
            val value = TypedValue()
            return context.theme.resolveAttribute(attr, value, true) && value.data != 0
        }

        /** A number of the look without a unit, or [default] in a theme with the stock look. */
        @JvmStatic
        fun numberOf(context: Context, @AttrRes attr: Int, default: Float): Float {
            val value = TypedValue()
            if (!context.theme.resolveAttribute(attr, value, true)) return default
            return if (value.type == TypedValue.TYPE_FLOAT) value.float else value.data.toFloat()
        }

        /** A color of the look, or [default] in a theme with the stock look. */
        @JvmStatic
        @ColorInt
        fun colorOf(context: Context, @AttrRes attr: Int, @ColorInt default: Int): Int {
            val value = TypedValue()
            if (!context.theme.resolveAttribute(attr, value, true)) return default
            return if (value.resourceId != 0) context.getColor(value.resourceId) else value.data
        }

        /** The drawable of the look for [attr], or 0 if it has none. */
        @JvmStatic
        @DrawableRes
        fun drawableOf(context: Context, @AttrRes attr: Int): Int {
            val value = TypedValue()
            return if (context.theme.resolveAttribute(attr, value, true)) value.resourceId else 0
        }

        /**
         * How high the page of [context] has its bar with the large title, in pixels, or 0 if it
         * starts with the small one. That is the case on a low page, such as in landscape.
         */
        @JvmStatic
        fun headerHeightOf(context: Context): Int {
            val page = context.resources.configuration.screenHeightDp
            if (page < MIN_PAGE_WITH_HEADER_DP) return 0
            val proportion = numberOf(context, R.attr.settingsLookHeaderProportion, 0f)
            val density = context.resources.displayMetrics.density
            return maxOf(
                sizeOf(context, R.attr.settingsLookHeaderHeight, 0),
                (proportion * page * density).toInt(),
            )
        }

        private const val MIN_PAGE_WITH_HEADER_DP = 480
    }
}

/** What the user chose for the pages of an app. */
data class SettingsLookChoice(
    val look: SettingsLook,
    val isGray: Boolean,
    val dialogs: SettingsLook = SettingsLook.STOCK,
) {

    /**
     * Puts the look on [theme], after the [widgets] that it has in common with the others. The
     * [dialogWidgets] are those that the looks of dialogs have in common.
     */
    fun applyTo(theme: Resources.Theme, @StyleRes widgets: Int, @StyleRes dialogWidgets: Int = 0) {
        // First, as the gray of the pages has a color for dialogs too.
        if (dialogs != SettingsLook.STOCK) {
            if (dialogWidgets != 0) theme.applyStyle(dialogWidgets, true)
            theme.applyStyle(dialogs.dialogOverlay, true)
        }
        if (look == SettingsLook.STOCK) return
        if (widgets != 0) theme.applyStyle(widgets, true)
        theme.applyStyle(look.overlay, true)
        if (isGray) theme.applyStyle(look.grayOverlay, true)
        if (look.fontOverlay != 0 && SettingsLookFont.canUse(look.font, theme.resources)) {
            theme.applyStyle(look.fontOverlay, true)
        }
    }

    companion object {
        private const val TAG = "SettingsLook"
        private const val SETTING_SYSTEM_STYLE = "system_style"
        private const val EXTRA_IS_SETUP_FLOW = "isSetupFlow"

        private val NONE = SettingsLookChoice(SettingsLook.STOCK, false)

        /** The apps whose pages are made for this. Others that use SettingsLib stay as they are. */
        private val PACKAGES = setOf(
            "com.android.settings",
            "com.crdroid.themestore",
            "org.lineageos.lineageparts",
        )

        /** Reads what [activity] should look like. The setup wizard always has the stock look. */
        fun read(activity: Activity): SettingsLookChoice {
            if (activity.packageName !in PACKAGES) return NONE
            return try {
                if (activity.intent?.getBooleanExtra(EXTRA_IS_SETUP_FLOW, false) == true) NONE
                else read { key, default ->
                    Settings.Secure.getInt(activity.contentResolver, key, default)
                }
            } catch (e: RuntimeException) {
                Log.w(TAG, "Using the stock look", e)
                NONE
            }
        }

        /** Takes the choice from [setting], which gets a key and its default. */
        fun read(setting: (String, Int) -> Int): SettingsLookChoice {
            val look = read(setting, SettingsLook.SETTING)
            val dialogs = read(setting, SettingsLook.SETTING_DIALOGS)
            val isGray =
                look != SettingsLook.STOCK && setting(SettingsLook.SETTING_GRAY, 1) != 0
            return SettingsLookChoice(look, isGray, dialogs)
        }

        private fun read(setting: (String, Int) -> Int, key: String): SettingsLook {
            val own = setting(key, SettingsLook.FOLLOW)
            return SettingsLook.of(
                if (own == SettingsLook.FOLLOW) {
                    setting(SETTING_SYSTEM_STYLE, SettingsLook.STOCK.value)
                } else {
                    own
                })
        }
    }
}
