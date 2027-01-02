/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.bouncer.ui.composable

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.systemui.bouncer.ui.viewmodel.BouncerOverlayContentViewModel
import com.android.systemui.bouncer.ui.viewmodel.PinBouncerViewModel
import com.android.systemui.style.SystemStyle
import com.android.systemui.style.SystemStyle.Part
import com.android.systemui.style.rememberLightFont
import com.android.systemui.style.rememberSystemStyle
import com.android.systemui.style.rememberSystemStyleFont

/**
 * The sizes and colors of the pages for the PIN, the password and the pattern in a [style]. They
 * are those of HyperOS 4, ColorOS 17 and One UI 9. All are light on dark, whatever the theme is. What
 * the pages do is up to the view models, a look never changes it.
 */
internal class BouncerLook(
    val style: SystemStyle,
    /** How dark it is over the blurred wallpaper. */
    val dim: Float,
    val pad: Pad,
    val dots: Dots,
    val message: TextStyle,
    val subMessage: TextStyle,
    val action: Action,
    val pattern: Pattern,
    val field: Field,
) {
    class Pad(
        val keySize: Dp,
        val columnGap: Dp,
        val rowGap: Dp,
        val digitSize: Dp,
        val digitColor: Color,
        val digitFont: FontFamily?,
        val digitWeight: FontWeight,
        /** Zero if the keys have no letters. */
        val letterSize: Dp,
        val letterColor: Color,
        val fill: Color,
        val pressedFill: Color,
        val rim: Brush? = null,
        /** How much the digits and letters are above the middle of their key. */
        val letterRise: Dp = 0.dp,
        /** Whether the keys to delete and to confirm look like the digits, and are always there. */
        val hasActionKeys: Boolean = false,
        /** Whether the key to delete is after the zero, and the one to confirm before it. */
        val isDeleteLast: Boolean,
    ) {
        val width: Dp
            get() = keySize * 3 + columnGap * 2
    }

    class Dots(
        val size: Dp,
        val gap: Dp,
        val color: Color,
        /** Of a place without a digit, where the length of the PIN is known. */
        val emptyColor: Color,
        /** The line around an empty place, zero for a filled one. */
        val emptyLine: Dp,
        /** The height of the line with the dots. */
        val height: Dp,
    )

    /** The button for the emergency call or back to a call. */
    class Action(
        val text: TextStyle,
        val fill: Color,
        val padding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
    )

    class Pattern(val size: Dp, val dotSize: Dp, val dotColor: Color, val line: Dp)

    class Field(val size: DpSize, val corner: Dp, val fill: Color, val textSize: TextUnit)
}

/** The look of the bouncer, null for the one of AOSP. */
internal val LocalBouncerLook = compositionLocalOf<BouncerLook?> { null }

/** The look that the user chose. The pages of a SIM and of other ways to unlock do not have one. */
@Composable
internal fun rememberBouncerLook(viewModel: BouncerOverlayContentViewModel): BouncerLook? {
    val style = rememberSystemStyle(Part.LOCK_SCREEN)
    val regular = rememberSystemStyleFont(style, 400)
    val medium = rememberSystemStyleFont(style, 600)
    val light = rememberLightFont()
    val look =
        remember(style, regular, medium, light) {
            when (style) {
                SystemStyle.COLOR_OS -> colorOsBouncer(regular)
                SystemStyle.ONE_UI -> oneUiBouncer(regular, medium)
                SystemStyle.HYPER_OS -> hyperOsBouncer(light)
                SystemStyle.STOCK -> null
            }
        }
    val isSim = (viewModel.authMethodViewModel as? PinBouncerViewModel)?.isSimAreaVisible == true
    return look?.takeIf { !isSim && !viewModel.shouldShowSecureLockDeviceBiometricAuth }
}

private fun white(alpha: Float) = Color.White.copy(alpha = alpha)

private fun colorOsBouncer(font: FontFamily?) =
    BouncerLook(
        style = SystemStyle.COLOR_OS,
        dim = .2f,
        pad =
            BouncerLook.Pad(
                keySize = 68.dp,
                columnGap = 22.dp,
                rowGap = 18.dp,
                digitSize = 30.dp,
                digitColor = Color.White,
                digitFont = font,
                digitWeight = FontWeight.Medium,
                letterSize = 0.dp,
                letterColor = Color.Transparent,
                fill = white(.2f),
                pressedFill = white(.45f),
                rim = Brush.verticalGradient(listOf(white(.5f), white(.05f), white(.2f))),
                isDeleteLast = true,
            ),
        dots =
            BouncerLook.Dots(
                size = 10.dp,
                gap = 12.dp,
                color = Color.White,
                emptyColor = white(.15f),
                emptyLine = 0.dp,
                height = 10.dp,
            ),
        message =
            TextStyle(
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = font,
            ),
        subMessage = TextStyle(color = white(.7f), fontSize = 14.sp, fontFamily = font),
        action =
            BouncerLook.Action(
                TextStyle(
                    color = white(.82f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = font,
                ),
                fill = white(.1f),
            ),
        pattern = BouncerLook.Pattern(270.dp, dotSize = 12.dp, white(.4f), line = 3.dp),
        field = BouncerLook.Field(DpSize(248.dp, 48.dp), corner = 24.dp, white(.15f), 16.sp),
    )

private fun oneUiBouncer(regular: FontFamily?, semiBold: FontFamily?): BouncerLook {
    val color = Color(0xFFFAFAFA)
    // One UI takes color out of the blur under its keys, and makes the light parts darker.
    val oneUiKey = Color(0x78717171)
    return BouncerLook(
        style = SystemStyle.ONE_UI,
        dim = .3f,
        pad =
            BouncerLook.Pad(
                keySize = 64.dp,
                columnGap = 30.7.dp,
                rowGap = 16.5.dp,
                digitSize = 26.dp,
                digitColor = color,
                digitFont = regular,
                digitWeight = FontWeight.Normal,
                letterSize = 9.dp,
                letterColor = color,
                fill = oneUiKey,
                pressedFill = white(.4f),
                letterRise = 1.5.dp,
                hasActionKeys = true,
                isDeleteLast = false,
            ),
        dots =
            BouncerLook.Dots(
                size = 10.dp,
                gap = 12.dp,
                color = color,
                // One UI does not tell how long the PIN is, but it can be seen here.
                emptyColor = color.copy(alpha = .25f),
                emptyLine = 0.dp,
                height = 34.dp,
            ),
        message = TextStyle(color = color, fontSize = 18.sp, fontFamily = regular),
        subMessage = TextStyle(color = color, fontSize = 13.sp, fontFamily = regular),
        action =
            BouncerLook.Action(
                TextStyle(
                    color = color,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = semiBold,
                ),
                fill = oneUiKey,
                padding = PaddingValues(horizontal = 20.dp, vertical = 9.dp),
            ),
        pattern = BouncerLook.Pattern(255.dp, dotSize = 11.5.dp, color, line = 4.25.dp),
        field =
            BouncerLook.Field(
                DpSize(Dp.Unspecified, 44.dp),
                corner = 22.dp,
                color.copy(alpha = .17f),
                17.sp,
            ),
    )
}

private fun hyperOsBouncer(light: FontFamily?) =
    BouncerLook(
        style = SystemStyle.HYPER_OS,
        dim = .45f,
        pad =
            BouncerLook.Pad(
                keySize = 62.dp,
                columnGap = 62.dp,
                rowGap = 0.dp,
                digitSize = 31.dp,
                digitColor = white(.9f),
                digitFont = light,
                digitWeight = FontWeight.Light,
                letterSize = 8.7.dp,
                letterColor = white(.5f),
                fill = Color.Transparent,
                pressedFill = white(.31f),
                isDeleteLast = true,
            ),
        dots =
            BouncerLook.Dots(
                size = 12.4.dp,
                gap = 25.3.dp,
                color = Color.White,
                emptyColor = white(.7f),
                emptyLine = 1.45.dp,
                height = 41.dp,
            ),
        message =
            TextStyle(color = Color.White, fontSize = 18.9.sp, fontWeight = FontWeight.Medium),
        subMessage = TextStyle(color = white(.5f), fontSize = 13.8.sp),
        action =
            BouncerLook.Action(
                TextStyle(color = white(.7f), fontSize = 15.sp),
                fill = Color.Transparent,
            ),
        pattern = BouncerLook.Pattern(290.dp, dotSize = 12.dp, white(.71f), line = 3.1.dp),
        field = BouncerLook.Field(DpSize(280.dp, 46.6.dp), corner = 20.dp, white(.14f), 17.sp),
    )
