/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions.style

import android.graphics.Matrix
import android.graphics.SweepGradient
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** What is at an end of the slider. */
internal class PowerSliderSide(val icon: ImageBitmap?, val color: Color)

/** Where the knob is. Only the drawing reads [offset], so a frame of a drag is only a draw. */
@Stable
private class PowerSliderState(
    private val scope: CoroutineScope,
    private val view: View,
    private val slide: MutableFloatState,
) {
    var travel: PowerSliderTravel? = null
    private val offsetState = mutableFloatStateOf(0f)
    var offset: Float
        get() = offsetState.floatValue
        private set(value) {
            offsetState.floatValue = value
            slide.floatValue = (travel?.progress(value) ?: 0f) * sign(value)
        }

    var isHeld by mutableStateOf(false)
        private set

    private var reached: PowerSliderEnd? = null
    private var pull = 0f
    private var settling: Job? = null

    /** Keeps the knob where it is, also in the middle of its way back. */
    fun hold() {
        settling?.cancel()
        settling = null
        pull = offset
        isHeld = true
    }

    fun drag(amount: Float) {
        val travel = travel ?: return
        pull += amount
        offset = travel.offsetFor(pull)
        val end = travel.endAt(offset, reached)
        if (end == reached) return
        reached = end
        view.performHapticFeedback(
            if (end != null) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
            else HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE
        )
    }

    /**
     * Lets the knob go back to the middle. Returns the end that it was at. A gesture that the
     * system took away, which is not [isLifted], never counts.
     */
    fun release(isLifted: Boolean): PowerSliderEnd? {
        val end = reached.takeIf { isLifted }
        reached = null
        isHeld = false
        if (end != null) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        if (offset != 0f) {
            settling =
                scope.launch {
                    animate(
                        initialValue = offset,
                        targetValue = 0f,
                        animationSpec = spring(Spring.DampingRatioNoBouncy, RETURN_STIFFNESS),
                    ) { value, _ ->
                        offset = value
                    }
                }
        }
        return end
    }

    private companion object {
        const val RETURN_STIFFNESS = 800f
    }
}

/**
 * A bar with a knob in the middle. Lifting the finger while the knob is at an end calls [onSlid],
 * anywhere else the knob goes back. An end without a side has no action. Lying down it is mirrored
 * from right to left.
 *
 * It has no semantics of its own: its two actions have to be reachable in another way as well.
 */
@Composable
internal fun PowerSlider(
    look: PowerMenuLook.Slider,
    first: PowerSliderSide?,
    second: PowerSliderSide?,
    isVertical: Boolean,
    length: Dp,
    /** Gets how far the knob is, from -1 at the first end to 1 at the second one. */
    slide: MutableFloatState,
    onSlid: (PowerSliderEnd) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val state = remember(view, scope, slide) { PowerSliderState(scope, view, slide) }
    val currentOnSlid by rememberUpdatedState(onSlid)
    val density = LocalDensity.current
    val travel =
        remember(density, length, look, first != null, second != null) {
            with(density) {
                PowerSliderTravel(
                    length.toPx(),
                    look.knobSize.toPx(),
                    look.inset.toPx(),
                    hasFirst = first != null,
                    hasSecond = second != null,
                )
            }
        }
    state.travel = travel
    // The offset goes from the first to the second end, the screen always from left to right.
    val direction =
        if (!isVertical && LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val knobScale = animateFloatAsState(if (state.isHeld) look.heldScale else 1f, label = "knob")
    val trailTime = powerSliderTrailTime()
    val trailAlpha = animateFloatAsState(if (state.isHeld) 0f else 1f, label = "trail")

    Spacer(
        modifier
            .then(
                if (isVertical) Modifier.size(look.width, length)
                else Modifier.size(length, look.width)
            )
            .pointerInput(travel, isVertical, direction) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    var isLifted = false
                    var end: PowerSliderEnd? = null
                    state.hold()
                    try {
                        if (isVertical) {
                            val start =
                                awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                                    change.consume()
                                    state.drag(over)
                                }
                            if (start != null) {
                                isLifted =
                                    verticalDrag(start.id) { change ->
                                        state.drag(change.positionChange().y)
                                        change.consume()
                                    }
                            }
                        } else {
                            val start =
                                awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                    change.consume()
                                    state.drag(over * direction)
                                }
                            if (start != null) {
                                isLifted =
                                    horizontalDrag(start.id) { change ->
                                        state.drag(change.positionChange().x * direction)
                                        change.consume()
                                    }
                            }
                        }
                    } finally {
                        end = state.release(isLifted)
                    }
                    end?.let { currentOnSlid(it) }
                }
            }
            .drawWithCache {
                val middle = Offset(size.width / 2, size.height / 2)
                val corner = CornerRadius(look.width.toPx() / 2)
                val knobRadius = look.knobSize.toPx() / 2
                val arrows = arrowPath(ARROW_WIDTH.toPx(), isVertical)
                val arrowStroke =
                    Stroke(ARROW_STROKE.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val rim = if (look.hasRim) PowerSliderRim(size, RIM_WIDTH.toPx()) else null
                val iconShift = look.iconShift.toPx()
                val iconTint = ColorFilter.tint(Color.White)
                val trail =
                    PowerSliderTrail(this, look.trail, isVertical, length / look.length)
                onDrawBehind {
                    val offset = state.offset
                    val progress = travel.progress(offset)
                    val side = if (offset < 0) first else second
                    drawRoundRect(look.fill, cornerRadius = corner)
                    if (side != null && progress > 0f) {
                        if (look.isFilledFromEnd) {
                            drawRoundRect(
                                endBrush(side.color, offset * direction, isVertical),
                                cornerRadius = corner,
                            )
                        } else {
                            drawRoundRect(
                                side.color,
                                cornerRadius = corner,
                                alpha = progress * FILL_TINT,
                            )
                        }
                    }
                    rim?.run { draw(1f - progress * RIM_FADE) }
                    if (trailAlpha.value > 0f) {
                        val time = trailTime.value
                        val isMirrored = direction < 0
                        with(trail) {
                            if (first != null) draw(time, isToStart = !isMirrored, trailAlpha.value)
                            if (second != null) draw(time, isToStart = isMirrored, trailAlpha.value)
                        }
                    }
                    val x = middle.x + if (isVertical) 0f else offset * direction
                    val y = middle.y + if (isVertical) offset else 0f
                    val radius = knobRadius * knobScale.value
                    drawCircle(Color.White, radius, Offset(x, y))
                    if (side != null && progress > 0f) {
                        drawCircle(side.color, radius, Offset(x, y), alpha = progress * progress)
                    }
                    val arrowAlpha = 1f - progress * 2
                    if (look.arrowColor != null && arrowAlpha > 0f) {
                        translate(x, y) {
                            drawPath(arrows, look.arrowColor, alpha = arrowAlpha, style = arrowStroke)
                        }
                    }
                    for (index in 0..1) {
                        val icon = (if (index == 0) first else second)?.icon ?: continue
                        val at = (travel.max + iconShift) * if (index == 0) -1 else 1
                        val isOther = if (index == 0) offset > 0 else offset < 0
                        val iconX = middle.x + if (isVertical) 0f else at * direction
                        val iconY = middle.y + if (isVertical) at else 0f
                        drawImage(
                            icon,
                            topLeft = Offset(iconX - icon.width / 2f, iconY - icon.height / 2f),
                            alpha = if (isOther) otherSideAlpha(progress) else 1f,
                            colorFilter = iconTint,
                        )
                    }
                }
            }
    )
}

/** How much is left of what belongs to one action while the knob is on its way to the other. */
internal fun otherSideAlpha(progress: Float): Float = (1f - progress * 1.2f).coerceAtLeast(0f)

/** Lets [color] come in from the end that the knob goes to, the faster the nearer it is. */
private fun DrawScope.endBrush(color: Color, offset: Float, isVertical: Boolean): Brush {
    val length = if (isVertical) size.height else size.width
    val end = if (offset < 0) 0f else length
    val from = end + length * sign(offset) - offset * 2f
    val to = end - offset * 3.4f
    val colors = listOf(color, color.copy(alpha = 0f))
    return if (isVertical) Brush.verticalGradient(colors, from, to)
    else Brush.horizontalGradient(colors, from, to)
}

/** The light edge of the glass, which is the brightest at the upper left and the lower right. */
private class PowerSliderRim(private val size: Size, private val width: Float) {
    private val stroke = Stroke(width)
    private val corner = CornerRadius((minOf(size.width, size.height) - width) / 2)
    private val brush =
        ShaderBrush(
            SweepGradient(size.width / 2, size.height / 2, RimColors, null).apply {
                // It begins at the bottom.
                setLocalMatrix(
                    Matrix().apply { setRotate(90f, size.width / 2, size.height / 2) }
                )
            }
        )

    fun DrawScope.draw(alpha: Float) =
        drawRoundRect(
            brush,
            topLeft = Offset(width / 2, width / 2),
            size = Size(size.width - width, size.height - width),
            cornerRadius = corner,
            alpha = alpha,
            style = stroke,
        )

    private companion object {
        /** How much white, in steps around the slider. */
        val RimColors =
            floatArrayOf(.18f, .1f, .08f, .18f, .38f, .2f, .04f, .08f, .12f, .32f, .18f)
                .map { Color.White.copy(alpha = it).toArgb() }
                .toIntArray()
    }
}

/** Two arrows around the origin that point to the ends of the slider. */
private fun arrowPath(width: Float, isVertical: Boolean): Path {
    val path = Path()
    val half = width / 2
    for (sign in intArrayOf(-1, 1)) {
        // From the middle to the open side of an arrow, and to its tip.
        val open = sign * half * .67f
        val tip = sign * half * 1.66f
        if (isVertical) {
            path.moveTo(-half, open)
            path.lineTo(0f, tip)
            path.lineTo(half, open)
        } else {
            path.moveTo(open, -half)
            path.lineTo(tip, 0f)
            path.lineTo(open, half)
        }
    }
    return path
}

private val ARROW_WIDTH = 10.5.dp
private val ARROW_STROKE = 2.4.dp
private val RIM_WIDTH = 1.2.dp
private const val RIM_FADE = .9f
private const val FILL_TINT = .55f
