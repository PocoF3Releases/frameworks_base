/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions.style

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.systemui.charging.styles.OneUiFont
import com.android.systemui.cos.CosFont
import com.android.systemui.res.R
import com.android.systemui.style.SystemStyle

/**
 * The sizes and colors of a power menu. The sizes are the ones of ColorOS 17, HyperOS 4 and One UI
 * 9, the drawing is our own. All of them are light on dark, whatever the theme is.
 */
internal class PowerMenuLook(
    /** Null if power off and restart are buttons like the others. */
    val slider: Slider?,
    /** A round button, its icon and the color of an ordinary one. */
    val buttonSize: Dp,
    val buttonIconSize: Dp,
    val buttonFill: Color,
    val labelSize: TextUnit,
    /** Of the names, and of what is less important than they are. */
    val labelColor: Color,
    val powerOffFill: Color,
    val restartFill: Color,
    val emergencyFill: Color,
    val lockdownFill: Color = buttonFill,
    /** The icons of the system, and their size on a button. The other actions keep their own. */
    val icons: Map<PowerMenuRole, Int>,
    val roleIconSize: Dp = buttonIconSize,
    val labelWeight: FontWeight = FontWeight.Medium,
    /** How dark it is behind the menu, where that is blurred and where it can't be. */
    val blurredDim: Float,
    val plainDim: Float,
    val fontFamily: FontFamily?,
    /** Whether the settings of the power button are a link at the bottom. */
    val hasKeySettings: Boolean = false,
    /** Whether the other actions are texts on a pill, and not round buttons. */
    val hasTextButtons: Boolean = false,
    /** Whether the lockdown is at the top, in a circle as wide as the slider. */
    val hasLockOnTop: Boolean = false,
    /** Whether a text at the bottom says how to restart a device that hangs. */
    val hasRestartHint: Boolean = false,
    /** Between an icon and its name, and between two rows of them. */
    val labelGap: Dp = 6.dp,
    val rowGap: Dp = 20.dp,
    /** The same when there are two rows of two. */
    val squareRowGap: Dp = rowGap,
) {
    /** What moves in the slider while nobody holds it. */
    enum class Trail {
        ARROWS,
        DOTS,
    }

    class Slider(
        val width: Dp,
        val length: Dp,
        val knobSize: Dp,
        /** From the end of the slider to the knob there. */
        val inset: Dp,
        val iconSize: Dp,
        val fill: Color,
        /** How much the knob grows under the finger. */
        val heldScale: Float,
        /** From the slider to the room for the two names, and their size. */
        val nameGap: Dp,
        val nameSize: TextUnit,
        /** Whether it is up for power off and down for restart, or the other way around. */
        val isPowerOffFirst: Boolean,
        val trail: Trail,
        /** How much nearer to the slider the names are than the middle of their room. */
        val nameShift: Dp = 0.dp,
        /** From the place of the knob at an end to the icon there. */
        val iconShift: Dp = 0.dp,
        /** The two arrows on the knob, null for an empty one. */
        val arrowColor: Color? = null,
        val hasRim: Boolean = false,
        /** Whether the color of an action comes in from its end, and not everywhere at once. */
        val isFilledFromEnd: Boolean = false,
    )

    companion object {
        private val White = Color.White
        private const val PLAIN_DIM = .88f

        fun of(context: Context, style: SystemStyle): PowerMenuLook =
            when (style) {
                SystemStyle.HYPER_OS -> hyperOs(context)
                SystemStyle.ONE_UI -> oneUi(context)
                else -> colorOs(context)
            }

        private fun colorOs(context: Context): PowerMenuLook {
            val isNight = context.resources.configuration.isNightModeActive
            return PowerMenuLook(
                slider =
                    Slider(
                        width = 78.dp,
                        length = 300.dp,
                        knobSize = 48.dp,
                        inset = 12.dp,
                        iconSize = 24.dp,
                        fill = White.copy(alpha = .2f),
                        heldScale = 1.14f,
                        nameGap = 0.dp,
                        nameSize = 14.sp,
                        isPowerOffFirst = false,
                        trail = Trail.ARROWS,
                        nameShift = 2.dp,
                        iconShift = 3.dp,
                        isFilledFromEnd = true,
                    ),
                buttonSize = 46.dp,
                buttonIconSize = 20.dp,
                buttonFill = White.copy(alpha = .2f),
                labelSize = 14.sp,
                labelColor = White.copy(alpha = .5f),
                powerOffFill = Color(if (isNight) 0xFFEB493D else 0xFFEB3B2F),
                restartFill = Color(if (isNight) 0xFF24B232 else 0xFF00BD13),
                emergencyFill = Color(0xFFDF3F3A),
                icons =
                    mapOf(
                        PowerMenuRole.POWER_OFF to R.drawable.ic_power_menu_cos_power_off,
                        PowerMenuRole.RESTART to R.drawable.ic_power_menu_cos_restart,
                    ),
                blurredDim = .54f,
                plainDim = PLAIN_DIM,
                fontFamily = CosFont.family(context),
                hasLockOnTop = true,
            )
        }

        private fun hyperOs(context: Context): PowerMenuLook {
            val isNight = context.resources.configuration.isNightModeActive
            return PowerMenuLook(
                slider =
                    Slider(
                        width = 84.dp,
                        length = 338.dp,
                        knobSize = 72.dp,
                        inset = 6.dp,
                        iconSize = 28.dp,
                        fill = White.copy(alpha = .35f),
                        heldScale = 1.1f,
                        nameGap = 0.dp,
                        nameSize = 14.5.sp,
                        isPowerOffFirst = true,
                        trail = Trail.DOTS,
                        arrowColor = Color(0xFF4078EF),
                        hasRim = true,
                    ),
                buttonSize = 50.dp,
                buttonIconSize = 22.dp,
                buttonFill = White.copy(alpha = .1f),
                labelSize = 15.sp,
                labelColor = White.copy(alpha = .51f),
                powerOffFill = Color(if (isNight) 0xFFE52C20 else 0xFFFA311B),
                restartFill = Color(if (isNight) 0xFF10C550 else 0xFF36D167),
                emergencyFill = White.copy(alpha = .1f),
                icons =
                    mapOf(
                        PowerMenuRole.POWER_OFF to R.drawable.ic_power_menu_hyperos_power_off,
                        PowerMenuRole.RESTART to R.drawable.ic_power_menu_hyperos_restart,
                    ),
                blurredDim = .3f,
                plainDim = PLAIN_DIM,
                fontFamily = null,
                hasTextButtons = true,
                hasRestartHint = true,
            )
        }

        private fun oneUi(context: Context) =
            PowerMenuLook(
                slider = null,
                buttonSize = 70.dp,
                buttonIconSize = 36.dp,
                buttonFill = Color(0x3DFCFCFF),
                labelSize = 15.sp,
                labelColor = Color(0xFFFAFAFF),
                labelWeight = FontWeight.SemiBold,
                powerOffFill = Color(0xFF676E79),
                restartFill = Color(0xFF10C252),
                emergencyFill = Color(0xFFEE1F1F),
                lockdownFill = Color(0xFF03BAC9),
                icons =
                    mapOf(
                        PowerMenuRole.POWER_OFF to R.drawable.ic_power_menu_oneui_power_off,
                        PowerMenuRole.RESTART to R.drawable.ic_power_menu_oneui_restart,
                        PowerMenuRole.EMERGENCY to R.drawable.ic_power_menu_oneui_emergency,
                    ),
                roleIconSize = 44.dp,
                blurredDim = .58f,
                plainDim = PLAIN_DIM,
                fontFamily =
                    if (OneUiFont.isUsed(context)) FontFamily(Typeface(OneUiFont.typeface(context, 600)))
                    else null,
                hasKeySettings = true,
                labelGap = 1.dp,
                rowGap = 39.dp,
                squareRowGap = 48.dp,
            )
    }
}
