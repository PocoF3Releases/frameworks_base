/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget

import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.widget.theme.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.shape.ShapeAppearanceModel

/**
 * Gives the banners and buttons of a page the corners of a look. Their colors are those of the
 * system, which SettingsLookColors replaces.
 */
internal object SettingsLookParts {

    /** Adapts all that is in a new [row]. Nothing changes what has a shape of its own. */
    fun applyTo(row: View) {
        if (SettingsLook.of(row.context) == SettingsLook.STOCK) return
        val stockCorner =
            row.resources.getDimension(R.dimen.settingslib_expressive_radius_extralarge1)
        val corner =
            SettingsLook.sizeOf(
                row.context, LookR.attr.settingsLookCorner, stockCorner.toInt()).toFloat()
        adapt(row, row, stockCorner, corner)
    }

    private fun adapt(row: View, view: View, stockCorner: Float, corner: Float) {
        when (view) {
            is MaterialButton -> {
                adaptButton(row, view)
                return
            }
            is MaterialCardView -> if (view.radius == stockCorner) view.radius = corner
        }
        val background = view.background
        if (background is GradientDrawable && background.cornerRadius == stockCorner) {
            (background.mutate() as GradientDrawable).cornerRadius = corner
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                adapt(row, view.getChildAt(i), stockCorner, corner)
            }
        }
    }

    private fun adaptButton(row: View, button: MaterialButton) {
        // A button of a fixed size has only an icon, and the chosen one of a group has its shape.
        val params = button.layoutParams
        if (button.isCheckable || (params != null && params.width > 0)) return
        // Some buttons have a theme of their own, so the row is asked for the sizes.
        val corner = SettingsLook.sizeOf(row.context, LookR.attr.settingsLookButtonCorner, 0)
        button.shapeAppearanceModel =
            ShapeAppearanceModel.builder().setAllCornerSizes(corner.toFloat()).build()
        if (button.parent === row) {
            button.minimumHeight =
                SettingsLook.sizeOf(
                    row.context, LookR.attr.settingsLookButtonHeight, button.minimumHeight) +
                    button.insetTop + button.insetBottom
        }
    }
}
