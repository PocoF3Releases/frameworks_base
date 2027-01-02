/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import androidx.core.view.children
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.widget.theme.R

/**
 * The buttons of an alert dialog in a look: as wide as each other, and stacked if there are too many
 * of them or if the text of one does not fit.
 */
class SettingsLookButtonBar
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : LinearLayout(context, attrs) {

    private val spacing =
        SettingsLook.sizeOf(context, LookR.attr.settingsLookDialogButtonSpacing, 0)
    private val maxInRow =
        TypedValue().let {
            context.theme.resolveAttribute(LookR.attr.settingsLookDialogButtonsInRow, it, true)
            it.data
        }

    override fun onFinishInflate() {
        super.onFinishInflate()
        val main = findViewById<Button>(android.R.id.button1)
        when (SettingsLook.numberOf(context, LookR.attr.settingsLookDialogButtons, 0f).toInt()) {
            BUTTONS_TONAL -> {
                main.setBackgroundResource(R.drawable.settingslib_look_dialog_button)
                main.setTextColor(
                    context.getColorStateList(R.color.settingslib_look_dialog_button_accent_text))
            }
            BUTTONS_TEXT -> {
                for (button in children) {
                    button.setBackgroundResource(R.drawable.settingslib_look_dialog_button_plain)
                }
                main.setTextColor(
                    context.getColorStateList(R.color.settingslib_look_dialog_button_text))
                dividerDrawable = context.getDrawable(R.drawable.settingslib_look_dialog_button_line)
                val height =
                    SettingsLook.sizeOf(context, LookR.attr.settingsLookDialogButtonHeight, 0)
                dividerPadding =
                    (height - LINE_HEIGHT_DP * resources.displayMetrics.density).toInt() / 2
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        arrange(widthMeasureSpec)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        // The list above a stack must not take all of its room.
        val first = children.firstOrNull { it.visibility != View.GONE } ?: return
        minimumHeight = paddingTop + first.measuredHeight + paddingBottom
    }

    private fun arrange(widthMeasureSpec: Int) {
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val count = children.count { it.visibility != View.GONE }
        val widest =
            children
                .filter { it.visibility != View.GONE }
                .maxOfOrNull {
                    it.measure(unspecified, unspecified)
                    it.measuredWidth
                } ?: return
        val room =
            MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight -
                spacing * (count - 1)
        val fits =
            MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED ||
                widest * count <= room
        val isStacked = count > 1 && (count > maxInRow || !fits)
        if (isStacked != (orientation == VERTICAL)) {
            orientation = if (isStacked) VERTICAL else HORIZONTAL
            // The main button is the last one in a row and the first one in a stack.
            for (i in childCount - 2 downTo 0) bringChildToFront(getChildAt(i))
        }
        showDividers =
            if (isStacked || dividerDrawable == null) SHOW_DIVIDER_NONE else SHOW_DIVIDER_MIDDLE

        var space = 0
        for (button in children) {
            if (button.visibility == View.GONE) continue
            val params = button.layoutParams as LayoutParams
            params.width = if (isStacked) LayoutParams.MATCH_PARENT else 0
            params.weight = if (isStacked) 0f else 1f
            params.topMargin = if (isStacked) space else 0
            params.marginStart = if (isStacked) 0 else space
            params.marginEnd = 0
            params.resolveLayoutDirection(layoutDirection)
            space = spacing
        }
    }

    private companion object {
        // The values of settingsLookDialogButtons. The other one is what the styles have.
        const val BUTTONS_TONAL = 1
        const val BUTTONS_TEXT = 2
        const val LINE_HEIGHT_DP = 16
    }
}
