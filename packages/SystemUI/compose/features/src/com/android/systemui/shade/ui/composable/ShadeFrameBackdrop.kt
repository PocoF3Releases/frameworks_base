/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.shade.ui.composable

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.ElementKey
import com.android.internal.graphics.ColorUtils
import com.android.systemui.qs.shared.style.ShadeFrameGlass
import com.android.systemui.qs.shared.style.frameGlassBehind
import com.android.systemui.qs.shared.style.rememberCosShadeGlass
import com.android.systemui.qs.shared.style.rememberSystemDarkTheme
import com.android.systemui.shade.ui.ShadeColors
import com.android.systemui.style.ShadeFrame

/**
 * The parts of a [ShadeFrame] in the scenes. A panel gets the frame in three steps: it passes the
 * frame to `OverlayPanel`, which draws [ShadeFrameBackdrop] and leaves out the background of the
 * panel, puts [ShadeFrameStatusBar] in its header and begins its content with [ShadeFrameHeader].
 */
object ShadeFrameElements {
    val Backdrop = ElementKey("ShadeFrameBackdrop")
    val Header = ElementKey("ShadeFrameHeader")
}

/**
 * The backdrop of [frame] over the whole screen. It comes on top of the scrim of an overlay, or
 * [withScrim] in the place of one.
 */
@Composable
fun ContentScope.ShadeFrameBackdrop(
    frame: ShadeFrame,
    isTransparencyEnabled: Boolean,
    modifier: Modifier = Modifier,
    withScrim: Boolean = false,
) {
    val color = shadeFrameColor(frame, isTransparencyEnabled, withScrim)
    Spacer(modifier.element(ShadeFrameElements.Backdrop).fillMaxSize().background(color))
}

/**
 * The color of the backdrop of [frame]. The ColorOS glass or a [ShadeFrameGlass] takes its place,
 * and Liquid Glass and the color styles of the shade keep the colors that the user picked, in the
 * dark theme.
 *
 * @param withScrim whether the color also dims what is behind, where nothing else does
 */
@Composable
internal fun ContentScope.shadeFrameColor(
    frame: ShadeFrame,
    isTransparencyEnabled: Boolean,
    withScrim: Boolean,
): Color {
    val cosShadeGlass = rememberCosShadeGlass()
    val frameGlass = frameGlassBehind(contentKey, frame, isTransparencyEnabled)
    val isNight = rememberSystemDarkTheme()
    val context = LocalContext.current
    // Read the configuration to invalidate on changes
    LocalConfiguration.current
    if (isTransparencyEnabled && cosShadeGlass || frameGlass) return Color.Transparent
    if (ShadeColors.hasOwnPanel(context, isTransparencyEnabled)) {
        return Color(ShadeColors.shadePanel(context, isTransparencyEnabled, withScrim))
    }
    if (!isTransparencyEnabled && ShadeColors.isBlackTheme(context)) return Color.Black
    val backdrop = frame.backdrop(isTransparencyEnabled, isNight)
    if (!withScrim || !isTransparencyEnabled || !frame.hasScrim) return Color(backdrop)
    return Color(
        ColorUtils.compositeColors(backdrop, ShadeColors.shadePanelScrimBehind(context))
    )
}
