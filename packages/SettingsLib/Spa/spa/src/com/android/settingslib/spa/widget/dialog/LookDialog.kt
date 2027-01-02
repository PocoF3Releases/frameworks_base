/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.spa.widget.dialog

import android.view.Gravity
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.android.settingslib.spa.framework.theme.LocalSettingsLookDialogs
import com.android.settingslib.spa.framework.theme.SettingsLookDialogStyle

private val ButtonMinHeight = 50.dp
private val MaxWidth = 400.dp

/** The shape of a dialog in the look that the user chose, or [stock] without one. */
@Composable
internal fun lookDialogShape(stock: Shape): Shape = LocalSettingsLookDialogs.current?.shape ?: stock

/** The width of a dialog that has the style on a screen of the width [screen]. */
internal fun SettingsLookDialogStyle.widthOn(screen: Dp): Dp =
    (screen - margin * 2).coerceAtMost(MaxWidth)

/** Moves the dialog that this is called in to the bottom, in a look that has them there. */
@Composable
internal fun PlaceLookDialog() {
    val look = LocalSettingsLookDialogs.current?.takeIf { it.isAtBottom } ?: return
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val margin = with(LocalDensity.current) { look.margin.roundToPx() }
    SideEffect {
        window.setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        window.attributes = window.attributes.apply { y = margin }
    }
}

/**
 * The buttons of a dialog in the style [look]. They are as wide as each other, and the one that
 * confirms is above the other if the text of one does not fit.
 */
@Composable
internal fun LookDialogButtons(
    look: SettingsLookDialogStyle,
    confirmButton: AlertDialogButton?,
    dismissButton: AlertDialogButton?,
    onClick: (AlertDialogButton) -> Unit,
) {
    val modifier = Modifier.heightIn(min = ButtonMinHeight)
    Layout(
        content = {
            dismissButton?.let {
                FilledTonalButton({ onClick(it) }, modifier, it.enabled, look.buttonShape) {
                    Text(it.text, fontSize = look.buttonSize)
                }
            }
            confirmButton?.let {
                Button({ onClick(it) }, modifier, it.enabled, look.buttonShape) {
                    Text(it.text, fontSize = look.buttonSize)
                }
            }
        }
    ) { measurables, constraints ->
        if (measurables.isEmpty()) return@Layout layout(0, 0) {}
        val spacing = look.buttonSpacing.roundToPx()
        val share =
            (constraints.maxWidth - spacing * (measurables.size - 1)) / measurables.size
        val isStacked =
            measurables.size > 1 &&
                measurables.any { it.maxIntrinsicWidth(Constraints.Infinity) > share }
        val width = if (isStacked) constraints.maxWidth else share
        val buttons =
            measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
        val height =
            if (isStacked) buttons.sumOf { it.height } + spacing * (buttons.size - 1)
            else buttons.maxOf { it.height }
        layout(constraints.maxWidth, height) {
            var x = 0
            var y = 0
            for (button in if (isStacked) buttons.asReversed() else buttons) {
                button.placeRelative(x, y)
                if (isStacked) y += button.height + spacing else x += width + spacing
            }
        }
    }
}
