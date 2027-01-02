/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.style

import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.widget.TextView
import kotlin.math.roundToInt

/** Gives [text] the size, font and color of a [ShadeLabel], and the font it came with back. */
class ShadeLabelView(private val text: TextView) {
    private val stockSize = text.textSize
    private val stockTypeface: Typeface? = text.typeface
    private var isStyled = false

    /** Nothing changes while [frame] is null, unless it was there before. */
    fun update(frame: ShadeFrame?, label: ShadeLabel?) {
        if (frame == null || label == null) {
            if (!isStyled) return
            isStyled = false
            text.setTextSize(TypedValue.COMPLEX_UNIT_PX, stockSize)
            text.typeface = stockTypeface
            return
        }
        isStyled = true
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, label.size)
        text.typeface =
            systemStyleTypeface(text.context, frame.style, label.weight)
                ?: Typeface.create(stockTypeface, label.weight, /* italic= */ false)
        text.setTextColor(Color.argb((label.alpha * 255).roundToInt(), 255, 255, 255))
    }
}
