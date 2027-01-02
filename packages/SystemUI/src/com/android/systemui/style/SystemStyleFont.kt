/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.style

import android.content.Context
import android.graphics.Typeface as AndroidTypeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface
import com.android.systemui.charging.styles.OneUiFont
import com.android.systemui.cos.CosFont

/** The font of [style] with [weight] for a view, null to keep the one it has. */
fun systemStyleTypeface(context: Context, style: SystemStyle, weight: Int): AndroidTypeface? =
    when (style) {
        SystemStyle.COLOR_OS -> CosFont.typeface(context, weight)
        SystemStyle.ONE_UI -> OneUiFont.typeface(context, weight)
        SystemStyle.HYPER_OS,
        SystemStyle.STOCK -> null
    }

/**
 * A light font for large figures, as HyperOS has them, null where the user picked a font. The ones
 * of the theme come in fixed weights.
 */
@Composable
fun rememberLightFont(): FontFamily? {
    val context = LocalContext.current
    // A new font comes with a new configuration.
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        LightFont.takeIf { CosFont.isSystemFontDefault(context) }
    }
}

private val LightFont =
    FontFamily(
        Font(
            DeviceFontFamilyName("google-sans-flex"),
            FontWeight.Light,
            variationSettings = FontVariation.Settings(FontVariation.weight(300)),
        )
    )

/**
 * The font of [style], null for the one of the system. A font that the user picked stays. The one of
 * One UI has only [weight].
 */
@Composable
fun rememberSystemStyleFont(style: SystemStyle, weight: Int): FontFamily? {
    val context = LocalContext.current
    // A new font comes with a new configuration.
    val configuration = LocalConfiguration.current
    return remember(style, weight, context, configuration) {
        when (style) {
            SystemStyle.COLOR_OS -> CosFont.family(context)
            SystemStyle.ONE_UI ->
                if (OneUiFont.isUsed(context)) {
                    FontFamily(Typeface(OneUiFont.typeface(context, weight)))
                } else {
                    null
                }
            SystemStyle.HYPER_OS,
            SystemStyle.STOCK -> null
        }
    }
}
