/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.look

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

/** The font of a look, the one that the other parts of that system style have. */
object SettingsLookFont {
    // What the system itself uses. With another font the user made a choice, which stays.
    private val DEFAULT_FAMILIES = listOf("sans-serif", "google-sans", "gsf-", "variable-")
    private const val USER_FAMILY = "user-custom-font"

    /** The name of the font that the theme of [context] has, or null for that of the system. */
    @JvmStatic
    fun familyOf(context: Context): String? {
        val value = TypedValue()
        if (!context.theme.resolveAttribute(R.attr.settingsLookFont, value, true)) return null
        return value.string?.toString()
    }

    /** The font for texts of any weight, that of the look or the one of the system. */
    @JvmStatic
    fun typefaceOf(context: Context): Typeface =
        Typeface.create(familyOf(context) ?: bodyFamilyOf(context.resources), Typeface.NORMAL)

    /** Whether the phone has [family], and the user did not pick another font. */
    internal fun canUse(family: String, resources: Resources): Boolean =
        hasFamily(family) && !hasFamily(USER_FAMILY) && isDefault(bodyFamilyOf(resources))

    internal fun isDefault(family: String): Boolean =
        family.isEmpty() || DEFAULT_FAMILIES.any { family.startsWith(it, ignoreCase = true) }

    private fun hasFamily(family: String) =
        Typeface.create(family, Typeface.NORMAL) != Typeface.DEFAULT

    @SuppressLint("DiscouragedApi")
    private fun bodyFamilyOf(resources: Resources): String {
        val id = resources.getIdentifier("config_bodyFontFamily", "string", "android")
        return if (id == 0) "" else resources.getString(id)
    }

    /** Draws all texts in [view] in the font of the look. Each keeps its weight. */
    @JvmStatic
    fun applyTo(view: View) {
        val family = familyOf(view.context) ?: return
        applyTo(view, Typeface.create(family, Typeface.NORMAL))
    }

    private fun applyTo(view: View, font: Typeface) {
        if (view is TextView) {
            val own = view.typeface
            // Codes and numbers in columns keep the font with letters of one width.
            if (own != Typeface.MONOSPACE) {
                view.typeface =
                    Typeface.create(font, own?.weight ?: 400, own?.isItalic ?: false)
            }
        } else if (view is ViewGroup) {
            for (i in 0 until view.childCount) applyTo(view.getChildAt(i), font)
        }
    }
}
