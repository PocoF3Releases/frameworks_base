/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.systemui.cos.cosSpring
import com.android.systemui.globalactions.style.PowerMenuBackdrop
import com.android.systemui.qs.shared.style.LocalGlassBlurAlpha
import com.android.systemui.qs.shared.style.LocalGlassClipBottom
import com.android.systemui.shade.rememberShadeBlur
import com.android.systemui.shade.ui.ShadeColors
import com.android.systemui.statusbar.BlurUtils

/**
 * The whole screen of a submenu: what is behind it blurs and gets dark while the card grows out of
 * the tile. Back and a touch beside the card send it back there.
 *
 * @param origin where the tile is on the screen, null if it isn't known
 * @param onClosed called once nothing is visible anymore
 */
@Composable
internal fun SubmenuScreen(
    submenu: Submenu,
    look: SubmenuLook,
    blurUtils: BlurUtils,
    origin: RectF?,
    onClosed: () -> Unit,
) {
    val openness = remember { Animatable(0f) }
    var isClosing by remember { mutableStateOf(false) }
    val close = { isClosing = true }
    LaunchedEffect(isClosing) {
        if (isClosing) {
            openness.animateTo(0f, CloseSpring)
            onClosed()
        } else {
            openness.animateTo(1f, OpenSpring)
        }
    }
    val goBack = { submenu.question?.onCancel?.invoke() ?: close() }
    BackHandler(onBack = goBack)

    val isBlurred = remember { blurUtils.supportsBlursOnWindows() }
    val context = LocalContext.current
    val isBlurOn = rememberShadeBlur() && remember { PowerMenuBackdrop.isBlurWanted(context) }
    val hasGlass =
        look.hasGlass && isBlurred && isBlurOn && !ShadeColors.hasOwnPanel(context, isBlurred)
    Box(
        modifier =
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            // A card that goes away must not do anything.
                            if (isClosing) event.changes.forEach { it.consume() }
                        }
                    }
                }
                .pointerInput(Unit) { detectTapGestures { goBack() } },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = {
                if (hasGlass) {
                    // The dark layer is a part of the glass, or it would darken the card as well.
                    val material = BackgroundBlurDrawable.MATERIAL_HYPER_OS_PANEL
                    PowerMenuBackdrop(it, blurUtils, blurredDim = 0f, look.plainDim, material)
                } else {
                    PowerMenuBackdrop(it, blurUtils, look.blurredDim, look.plainDim)
                }
            },
            update = { it.setAmount(openness.value.coerceIn(0f, 1f)) },
            modifier = Modifier.fillMaxSize(),
        )
        var place by remember { mutableStateOf(Offset.Zero) }
        var height by remember { mutableFloatStateOf(0f) }
        // The glass is a part of the blur of the window, which does not know the layer of the card:
        // it comes in while the card is almost there, and ends where the card is cut.
        val glass =
            remember(openness) {
                { ((openness.value - GLASS_START) / (1f - GLASS_START)).coerceIn(0f, 1f) }
            }
        val glassBottom =
            remember(openness, origin) {
                {
                    if (origin == null || origin.isEmpty) Float.POSITIVE_INFINITY
                    else
                        lerp(origin.top, place.y, openness.value) +
                            lerp(origin.height(), height, openness.value)
                }
            }
        // Around the card, as what the card itself reports moves with its layer.
        Box(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = look.width)
                .onGloballyPositioned {
                    place = it.positionOnScreen()
                    height = it.size.height.toFloat()
                }
        ) {
            CompositionLocalProvider(
                LocalGlassBlurAlpha provides glass,
                LocalGlassClipBottom provides glassBottom,
            ) {
                SubmenuCard(
                    submenu = submenu,
                    look = look,
                    isBlurred = isBlurred,
                    onDone = close,
                    modifier =
                        Modifier.fillMaxWidth()
                            .graphicsLayer {
                                growFrom(origin, place, openness.value, look.corner.toPx())
                            }
                            // Not beside the card, so it doesn't close.
                            .pointerInput(Unit) { detectTapGestures {} },
                    glass = glass.takeIf { hasGlass },
                )
            }
        }
    }
}

/**
 * Draws the card as large as the tile at [origin] and on top of it while [openness] is 0, and at
 * its own [place] at 1. The width scales it, and what is too high for the frame is cut.
 */
private fun GraphicsLayerScope.growFrom(
    origin: RectF?,
    place: Offset,
    openness: Float,
    corner: Float,
) {
    if (origin == null || origin.isEmpty || size.width <= 0f) {
        alpha = openness.coerceIn(0f, 1f)
        scaleX = lerp(START_SCALE, 1f, openness)
        scaleY = scaleX
        return
    }
    val scale = lerp(origin.width() / size.width, 1f, openness)
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = scale
    scaleY = scale
    translationX = lerp(origin.left - place.x, 0f, openness)
    translationY = lerp(origin.top - place.y, 0f, openness)
    alpha = (openness / FADE_PART).coerceIn(0f, 1f)
    shape = TopPart(lerp(origin.height(), size.height, openness) / scale, corner)
    clip = true
}

/** The upper [height] of something, with round corners. */
private data class TopPart(val height: Float, val corner: Float) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        RoundedCornerShape(corner)
            .createOutline(Size(size.width, height.coerceAtLeast(0f)), layoutDirection, density)
}

private const val START_SCALE = .9f
/** The part of the way after which the card can be seen in full. */
private const val FADE_PART = .35f
/** The part of the way after which the card turns into glass. */
private const val GLASS_START = .6f

private val OpenSpring: SpringSpec<Float> = cosSpring(bounce = .1f, response = .4f)
private val CloseSpring: SpringSpec<Float> = cosSpring(bounce = 0f, response = .3f)
