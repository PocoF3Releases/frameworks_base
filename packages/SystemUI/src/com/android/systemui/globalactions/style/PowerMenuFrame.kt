/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions.style

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import kotlin.math.max
import kotlin.math.min

/**
 * Puts [middle] into the middle of the whole screen, whatever is above and below it, as all three
 * systems do. It only leaves the middle if it would cover one of them. This has to fill the safe
 * area of the window.
 */
@Composable
internal fun PowerMenuFrame(
    top: @Composable () -> Unit,
    middle: @Composable () -> Unit,
    bottom: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val insets = WindowInsets.safeDrawing
    Layout(listOf(top, middle, bottom), modifier) { (tops, middles, bottoms), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val topParts = tops.map { it.measure(loose) }
        val bottomParts = bottoms.map { it.measure(loose) }
        val topHeight = topParts.sumOf { it.height }
        val bottomHeight = bottomParts.sumOf { it.height }
        val room = max(0, constraints.maxHeight - topHeight - bottomHeight)
        val middleParts = middles.map { it.measure(loose.copy(maxHeight = room)) }
        val middleHeight = middleParts.maxOfOrNull { it.height } ?: 0
        layout(constraints.maxWidth, constraints.maxHeight) {
            fun place(parts: List<Placeable>, start: Int) {
                var y = start
                for (part in parts) {
                    part.place((constraints.maxWidth - part.width) / 2, y)
                    y += part.height
                }
            }
            place(topParts, 0)
            place(bottomParts, constraints.maxHeight - bottomHeight)
            val y =
                powerMenuMiddle(
                    height = constraints.maxHeight,
                    insetTop = insets.getTop(this@Layout),
                    insetBottom = insets.getBottom(this@Layout),
                    top = topHeight,
                    bottom = bottomHeight,
                    middle = middleHeight,
                )
            for (part in middleParts) part.place((constraints.maxWidth - part.width) / 2, y)
        }
    }
}

/**
 * Where the middle begins in an area of [height], which is between two insets of the screen and has
 * [top] and [bottom] pixels in use at its ends.
 */
internal fun powerMenuMiddle(
    height: Int,
    insetTop: Int,
    insetBottom: Int,
    top: Int,
    bottom: Int,
    middle: Int,
): Int {
    val centered = (height + insetTop + insetBottom - middle) / 2 - insetTop
    return max(top, min(centered, height - bottom - middle))
}
