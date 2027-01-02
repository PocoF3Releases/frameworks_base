/*
 * Copyright (C) 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.shade.ui.composable

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import com.android.compose.animation.scene.ContentKey
import com.android.compose.animation.scene.SceneTransitionLayoutState
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.systemui.qs.shared.style.ColorOsPanelGlass
import com.android.systemui.qs.shared.style.LiquidGlassShade
import com.android.systemui.qs.shared.style.LocalGlassBlurAlpha
import com.android.systemui.qs.shared.style.ShadeFrameGlass
import com.android.systemui.qs.shared.style.glassBlurRegion
import com.android.systemui.qs.shared.style.rememberColorOsShade
import com.android.systemui.qs.shared.style.rememberCosShadeGlass
import com.android.systemui.scene.shared.model.Overlays
import com.android.systemui.scene.shared.model.Scenes
import com.android.systemui.statusbar.BlurUtils

private val Shades =
    setOf<ContentKey>(
        Scenes.Shade,
        Scenes.QuickSettings,
        Overlays.NotificationsShade,
        Overlays.QuickSettingsShade,
    )

/**
 * The glass of the ColorOS shade: one blur region of the panel material behind the whole shade, the
 * notifications and Quick Settings alike, so both sides of Dual Shade share it. The backgrounds of
 * the shade are clear over it.
 */
@Composable
fun CosShadeGlass(state: SceneTransitionLayoutState, isSplitShade: Boolean) {
    if (!rememberCosShadeGlass()) return
    val isColorOs = rememberColorOsShade()
    val visibility = rememberGlassVisibility(state, isColorOs, isSplitShade)
    val isDark = isSystemInDarkTheme()
    val material =
        if (isDark) BackgroundBlurDrawable.MATERIAL_PANEL_DARK
        else BackgroundBlurDrawable.MATERIAL_PANEL_LIGHT
    if (isColorOs) {
        DisposableEffect(isDark, visibility) {
            val panel = ColorOsPanelGlass.Panel(isDark, visibility)
            ColorOsPanelGlass.attach(panel)
            onDispose { ColorOsPanelGlass.detach(panel) }
        }
    }
    CompositionLocalProvider(LocalGlassBlurAlpha provides visibility) {
        Spacer(
            Modifier.fillMaxSize()
                .glassBlurRegion(
                    RectangleShape,
                    // Both are dark, the one of the light theme lets a little more through.
                    material = material,
                    // A full radius at a low alpha leaves a blurred ghost over the app.
                    fadeRadius = true,
                    keepWhenFaded = isColorOs,
                )
        )
    }
}

/**
 * The backdrops of HyperOS and One UI behind the scenes and overlays that have one, see
 * [ShadeFrameGlass]. They fade out while the [isScreenShown] without the shade, for a change of the
 * brightness.
 */
@Composable
fun ShadeFrameBackdrops(state: SceneTransitionLayoutState, isScreenShown: Boolean) {
    val shade = animateFloatAsState(if (isScreenShown) 0f else 1f, label = "ShadeFrameBackdrops")
    for ((material, contents) in ShadeFrameGlass.contents) {
        key(material) {
            val visibility =
                remember(state, contents) {
                    { shadeVisibility(state, ::leadingBlur, contents) * shade.value }
                }
            if (material == BackgroundBlurDrawable.MATERIAL_HYPER_OS_PANEL) {
                DisposableEffect(visibility) {
                    val panel =
                        ColorOsPanelGlass.Panel(isDark = true, visibility, isHyperOs = true)
                    ColorOsPanelGlass.attach(panel)
                    onDispose { ColorOsPanelGlass.detach(panel) }
                }
            }
            CompositionLocalProvider(LocalGlassBlurAlpha provides visibility) {
                Spacer(
                    Modifier.fillMaxSize()
                        .glassBlurRegion(
                            RectangleShape,
                            material = material,
                            fadeRadius = true,
                            // That of the window, which has to be blurred only once then.
                            blurRadius = BlurUtils.shadeBlurRadius?.toInt(),
                        )
                )
            }
        }
    }
}

/**
 * Fades out what a scene draws over the whole screen while the glass is shown. The glass is below
 * the scenes, so a scrim that a scene has for the wallpaper would darken the glass as well.
 */
@Composable
fun Modifier.hiddenByCosShadeGlass(
    state: SceneTransitionLayoutState,
    isSplitShade: Boolean,
): Modifier {
    if (!rememberCosShadeGlass()) {
        val contents = ShadeFrameGlass.contents.values.flatten().toSet()
        if (contents.isEmpty()) return this
        return graphicsLayer { alpha = 1f - shadeVisibility(state, ::leadingBlur, contents) }
    }
    val visibility = rememberGlassVisibility(state, rememberColorOsShade(), isSplitShade)
    return graphicsLayer { alpha = 1f - visibility() }
}

@Composable
private fun rememberGlassVisibility(
    state: SceneTransitionLayoutState,
    isColorOs: Boolean,
    isSplitShade: Boolean,
): () -> Float =
    remember(state, isColorOs, isSplitShade) {
        val blurAt: (Float) -> Float =
            if (isColorOs) {
                { shown -> LiquidGlassShade.colorOsBlurFraction(shown, isSplitShade) }
            } else {
                ::leadingBlur
            }
        val visibility = { shadeVisibility(state, blurAt) }
        visibility
    }

private fun shadeVisibility(
    state: SceneTransitionLayoutState,
    blurAt: (Float) -> Float,
    contents: Set<ContentKey> = Shades,
): Float {
    val transition = state.currentTransition
    val from = transition != null && transition.fromContent in contents
    val to = transition != null && transition.toContent in contents
    return when {
        from && to -> 1f
        to -> blurAt(transition!!.progress)
        from -> blurAt(1f - transition!!.progress)
        state.transitionState.currentScene in contents ||
            state.transitionState.currentOverlays.any { it in contents } -> 1f
        else -> 0f
    }
}

/**
 * Without the ColorOS shade the glass is mostly there early in the pull, so the panel unfolds over
 * blur rather than over the sharp screen; closing, it stays until the panel has nearly gone.
 */
private fun leadingBlur(shown: Float): Float =
    LinearOutSlowInEasing.transform((shown / BLUR_LEAD).coerceIn(0f, 1f))

private const val BLUR_LEAD = 0.35f
