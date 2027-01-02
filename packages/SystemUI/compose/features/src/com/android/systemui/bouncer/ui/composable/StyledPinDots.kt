/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.bouncer.ui.composable

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.android.systemui.style.SystemStyle

/**
 * A dot for each of the [entered] digits of a PIN, and an empty place for each one that is missing
 * if the [length] is known. It only gets how many digits there are, never which.
 */
@Composable
internal fun StyledPinDots(
    look: BouncerLook,
    entered: Int,
    length: Int?,
    modifier: Modifier = Modifier,
) {
    val dots = look.dots
    // HyperOS has a field for a PIN of any length, where the dots are closer.
    val hasField = length == null && look.style == SystemStyle.HYPER_OS
    Box(
        if (hasField) {
            modifier
                .size(PinFieldWidth, PinFieldHeight)
                .background(look.field.fill, RoundedCornerShape(PinFieldCorner))
                .clipToBounds()
        } else {
            modifier.height(dots.height)
        },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (hasField) FieldDotGap else dots.gap),
            verticalAlignment = Alignment.CenterVertically,
            // The last dots are in the middle when there are too many for the screen.
            modifier = Modifier.wrapContentSize(unbounded = true),
        ) {
            val places = maxOf(entered, length ?: 0)
            if (places == 0) Spacer(Modifier.width(dots.size))
            for (index in 0 until places) Dot(dots, isFilled = index < entered)
        }
    }
}

@Composable
private fun Dot(dots: BouncerLook.Dots, isFilled: Boolean) {
    val filled = remember { Animatable(0f) }
    LaunchedEffect(isFilled) { filled.animateTo(if (isFilled) 1f else 0f, tween(FILL_MILLIS)) }
    Spacer(
        Modifier.size(dots.size).drawBehind {
            val radius = size.minDimension / 2
            val line = dots.emptyLine.toPx()
            if (line > 0f) {
                drawCircle(dots.emptyColor, radius - line / 2, style = Stroke(line))
            } else {
                drawCircle(dots.emptyColor, radius)
            }
            if (filled.value > 0f) {
                drawCircle(dots.color, radius * filled.value.coerceAtMost(1f))
            }
        }
    )
}

private val PinFieldWidth = 298.dp
private val PinFieldHeight = 50.dp
private val PinFieldCorner = 18.dp
private val FieldDotGap = 10.dp
private const val FILL_MILLIS = 150
