/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.spa.widget.dialog

import android.view.Gravity
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.android.settingslib.spa.framework.theme.LocalSettingsLookDialogs
import com.android.settingslib.spa.framework.theme.SettingsLookDialogStyle
import com.android.settingslib.spa.framework.theme.SettingsLookDialogStyle.Buttons

private val MaxWidth = 400.dp

/** The shape of a dialog in the look that the user chose, or [stock] without one. */
@Composable
fun lookDialogShape(stock: Shape): Shape = LocalSettingsLookDialogs.current?.shape ?: stock

/** The width of a dialog that has the style on a screen of the width [screen]. */
internal fun SettingsLookDialogStyle.widthOn(screen: Dp): Dp =
    (screen - margin * 2).coerceAtMost(MaxWidth)

/** Moves the dialog that this is called in to the bottom, in a look that has them there. */
@Composable
fun PlaceLookDialog() {
    val look = LocalSettingsLookDialogs.current?.takeIf { it.isAtBottom } ?: return
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val margin = with(LocalDensity.current) { look.margin.roundToPx() }
    SideEffect {
        window.setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        window.attributes = window.attributes.apply { y = margin }
    }
}

/** The buttons of a dialog in the style [look], see [LookDialogButtonBar]. */
@Composable
internal fun LookDialogButtons(
    look: SettingsLookDialogStyle,
    confirmButton: AlertDialogButton?,
    dismissButton: AlertDialogButton?,
    onClick: (AlertDialogButton) -> Unit,
) {
    LookDialogButtonBar(look) {
        dismissButton?.let {
            LookDialogButton(look, { onClick(it) }, enabled = it.enabled, isMain = false) {
                Text(it.text)
            }
        }
        confirmButton?.let {
            LookDialogButton(look, { onClick(it) }, enabled = it.enabled) { Text(it.text) }
        }
    }
}

/** A button of a dialog in the style [look]. The main one has the color [mainColor]. */
@Composable
fun LookDialogButton(
    look: SettingsLookDialogStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isMain: Boolean = true,
    mainColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = look.buttonHeight),
        enabled = enabled,
        shape = look.buttonShape,
        colors = buttonColors(look.buttons, isMain, mainColor),
    ) {
        ProvideTextStyle(LocalTextStyle.current.copy(fontSize = look.buttonSize)) { content() }
    }
}

@Composable
private fun buttonColors(buttons: Buttons, isMain: Boolean, mainColor: Color): ButtonColors {
    val scheme = MaterialTheme.colorScheme
    // A button that deletes is red in all of them.
    val isPlain = !isMain || (buttons == Buttons.TEXT && mainColor == scheme.primary)
    return when {
        isMain && buttons == Buttons.FILLED ->
            ButtonDefaults.buttonColors(mainColor, contentColorFor(mainColor))
        else ->
            ButtonDefaults.buttonColors(
                containerColor =
                    if (buttons == Buttons.TEXT) Color.Transparent
                    else scheme.onSurface.copy(alpha = TONAL_ALPHA),
                contentColor = if (isPlain) scheme.onSurface else mainColor,
                disabledContainerColor = Color.Transparent,
            )
    }
}

private const val TONAL_ALPHA = 0.1f

/**
 * Puts the buttons in [buttons] next to each other, all with the same width. If the text of one does
 * not fit, they are stacked with the last one, which confirms, at the top.
 */
@Composable
fun LookDialogButtonBar(look: SettingsLookDialogStyle, buttons: @Composable () -> Unit) {
    Layout(buttons) { measurables, constraints ->
        if (measurables.isEmpty()) return@Layout layout(0, 0) {}
        val spacing = look.buttonSpacing.roundToPx()
        val share =
            (constraints.maxWidth - spacing * (measurables.size - 1)) / measurables.size
        val isStacked =
            measurables.size > 1 &&
                (measurables.size > look.maxButtonsInRow ||
                    measurables.any { it.maxIntrinsicWidth(Constraints.Infinity) > share })
        val width = if (isStacked) constraints.maxWidth else share
        val placeables =
            measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
        val height =
            if (isStacked) placeables.sumOf { it.height } + spacing * (placeables.size - 1)
            else placeables.maxOf { it.height }
        layout(constraints.maxWidth, height) {
            var x = 0
            var y = 0
            for (button in if (isStacked) placeables.asReversed() else placeables) {
                button.placeRelative(x, y)
                if (isStacked) y += button.height + spacing else x += width + spacing
            }
        }
    }
}
