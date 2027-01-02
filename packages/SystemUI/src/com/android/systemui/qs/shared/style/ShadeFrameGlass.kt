/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.shared.style

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.platform.LocalContext
import com.android.compose.animation.scene.ContentKey
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.systemui.shade.rememberShadeBlur
import com.android.systemui.shade.ui.ShadeColors
import com.android.systemui.style.ShadeFrame

/**
 * The backdrops of HyperOS and One UI as a material of the window blur, which SurfaceFlinger draws
 * below the whole shade. Glass on them is then not darkened by a layer of color on top of it, and
 * can take its light from what is behind the shade.
 *
 * Each scene and overlay with such a backdrop tells it here, and is clear itself.
 */
object ShadeFrameGlass {
    private val materials = mutableStateMapOf<ContentKey, Int>()

    /** What is on the backdrop of each material. */
    val contents: Map<Int, Set<ContentKey>>
        get() = materials.entries.groupBy({ it.value }, { it.key }).mapValues { it.value.toSet() }

    /** Whether [content] has such a backdrop. */
    fun isBehind(content: ContentKey): Boolean = content in materials

    internal fun put(content: ContentKey, material: Int) {
        materials[content] = material
    }

    internal fun remove(content: ContentKey) {
        materials.remove(content)
    }
}

/** The material of this backdrop, null for that of ColorOS, which has its own way. */
private val ShadeFrame.material: Int?
    get() =
        when (this) {
            ShadeFrame.COLOR_OS -> null
            ShadeFrame.ONE_UI -> BackgroundBlurDrawable.MATERIAL_ONE_UI_PANEL
            ShadeFrame.HYPER_OS -> BackgroundBlurDrawable.MATERIAL_HYPER_OS_PANEL
        }

/**
 * The material that the backdrop of [frame] is drawn with, or null if it is a color: without blur,
 * and with Liquid Glass or a shade color style, which go before the frame.
 */
@Composable
private fun frameMaterial(frame: ShadeFrame?, isBlurSupported: Boolean): Int? {
    // Read them all on every composition: skipping one behind && or || moves the slots of the rest.
    val shadeBlur = rememberShadeBlur()
    val cosShadeGlass = rememberCosShadeGlass()
    val hasOwnPanel = ShadeColors.hasOwnPanel(LocalContext.current, isBlurSupported)
    return frame?.material.takeIf {
        isBlurSupported && shadeBlur && !cosShadeGlass && !hasOwnPanel
    }
}

/**
 * Whether the tiles and cards on the backdrop of [frame] are glass. Only HyperOS has such, One UI
 * has flat colors.
 */
@Composable
fun rememberFrameHasGlass(frame: ShadeFrame?, isBlurSupported: Boolean): Boolean =
    frameMaterial(frame, isBlurSupported) == BackgroundBlurDrawable.MATERIAL_HYPER_OS_PANEL

/** Puts the backdrop of [frame] below [content], and returns whether it is there. */
@Composable
fun frameGlassBehind(content: ContentKey, frame: ShadeFrame, isBlurSupported: Boolean): Boolean {
    val material = frameMaterial(frame, isBlurSupported)
    DisposableEffect(content, material) {
        if (material != null) ShadeFrameGlass.put(content, material)
        onDispose { if (material != null) ShadeFrameGlass.remove(content) }
    }
    return material != null
}
