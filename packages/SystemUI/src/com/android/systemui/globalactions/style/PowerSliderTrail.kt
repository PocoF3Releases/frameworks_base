/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions.style

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos

/**
 * One of the arrows that run from the knob towards an end of the slider, over and over. They leave
 * one after the other, and the last one is the nearest to the knob and the brightest. The times are
 * parts of a round, [from] and [to] are the distances from the middle in dp.
 */
private class TrailArrow(
    val start: Float,
    val peak: Float,
    val end: Float,
    val from: Float,
    val to: Float,
    val alpha: Float,
) {
    fun alphaAt(time: Float): Float =
        when {
            time <= start || time >= end -> 0f
            time < peak -> alpha * (time - start) / (peak - start)
            else -> alpha * (end - time) / (end - peak)
        }

    fun distanceAt(time: Float): Float {
        val part = TrailEasing.transform(((time - start) / (end - start)).coerceIn(0f, 1f))
        return from + (to - from) * part
    }
}

/** How far the arrows are in their round, from 0 to 1. It rests at 1 without animations. */
@Composable
internal fun powerSliderTrailTime(): State<Float> =
    rememberInfiniteTransition(label = "trail")
        .animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(TRAIL_MILLIS, easing = LinearEasing)),
            label = "trail",
        )

/** Draws the arrows or dots of a slider of any length, which has [scale] of the usual one. */
internal class PowerSliderTrail(
    density: Density,
    private val kind: PowerMenuLook.Trail,
    private val isVertical: Boolean,
    private val scale: Float,
) {
    private val stroke =
        with(density) {
            Stroke(ArrowStroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        }
    private val toStart = arrow(density, -1)
    private val toEnd = arrow(density, 1)

    private fun arrow(density: Density, sign: Int): Path =
        with(density) {
            val half = ArrowWidth.toPx() / 2
            val tip = sign * ArrowHeight.toPx() / 2
            Path().apply {
                if (isVertical) {
                    moveTo(-half, -tip)
                    lineTo(0f, tip)
                    lineTo(half, -tip)
                } else {
                    moveTo(-tip, -half)
                    lineTo(tip, 0f)
                    lineTo(-tip, half)
                }
            }
        }

    /** Draws what runs to the left or the top, or to the other end of the slider. */
    fun DrawScope.draw(time: Float, isToStart: Boolean, alpha: Float) =
        when (kind) {
            PowerMenuLook.Trail.ARROWS -> drawArrows(time, isToStart, alpha)
            PowerMenuLook.Trail.DOTS -> drawDots(time, isToStart, alpha)
        }

    private fun DrawScope.drawDots(time: Float, isToStart: Boolean, alpha: Float) {
        for (index in 0 until DOTS) {
            val distance =
                (DotStart + DotStep * index).toPx() * scale * if (isToStart) -1 else 1
            drawCircle(
                DotColor,
                radius = DotSize.toPx() / 2,
                center =
                    Offset(
                        center.x + if (isVertical) 0f else distance,
                        center.y + if (isVertical) distance else 0f,
                    ),
                alpha = powerSliderDotAlpha(time, index) * alpha,
            )
        }
    }

    private fun DrawScope.drawArrows(time: Float, isToStart: Boolean, alpha: Float) {
        for (arrow in TrailArrows) {
            val arrowAlpha = arrow.alphaAt(time) * alpha
            if (arrowAlpha <= 0f) continue
            val distance = arrow.distanceAt(time).dp.toPx() * scale * if (isToStart) -1 else 1
            translate(
                center.x + if (isVertical) 0f else distance,
                center.y + if (isVertical) distance else 0f,
            ) {
                drawPath(
                    if (isToStart) toStart else toEnd,
                    Color.White,
                    alpha = arrowAlpha,
                    style = stroke,
                )
            }
        }
    }
}

/**
 * How bright a dot is at a [time] from 0 to 1. The one next to the knob, which has [index] 0, is the
 * first, so that the light runs to the end of the slider.
 */
internal fun powerSliderDotAlpha(time: Float, index: Int): Float {
    val own = (time - index * DOT_DELAY).mod(1f)
    val part = if (own < DOT_RISE) own / DOT_RISE else (1f - own) / (1f - DOT_RISE)
    return (1f - cos(PI.toFloat() * part)) / 2f
}

/** As in ColorOS 17, where a round has 60 frames. */
private val TrailArrows =
    listOf(
        TrailArrow(0f, 20 / 60f, 52 / 60f, from = 58.8f, to = 85.2f, alpha = .09f),
        TrailArrow(5 / 60f, 24 / 60f, 56 / 60f, from = 50f, to = 76.4f, alpha = .17f),
        TrailArrow(10 / 60f, 28 / 60f, 1f, from = 41.2f, to = 67.6f, alpha = .26f),
    )
private val TrailEasing = CubicBezierEasing(.33f, 0f, .67f, 1f)
private const val TRAIL_MILLIS = 1000
/** As in HyperOS 4. The distance is from the middle of the slider to the first dot. */
private const val DOTS = 3
private const val DOT_DELAY = .25f
private const val DOT_RISE = .36f
private val DotStart = 64.4.dp
private val DotStep = 12.2.dp
private val DotSize = 4.3.dp
private val DotColor = Color(0xFFD9D9D9)
private val ArrowWidth = 12.dp
private val ArrowHeight = 6.dp
private val ArrowStroke = 1.6.dp
