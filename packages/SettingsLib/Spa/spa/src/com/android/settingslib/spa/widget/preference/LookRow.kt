/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.spa.widget.preference

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.theme.SettingsLookStyle
import com.android.settingslib.spa.framework.theme.SettingsOpacity.alphaForEnabled

private val SpaceBeforeValue = 16.dp

/** The arrow at the end of a row in a look that has one. */
@Composable
fun RowArrow(
    look: SettingsLookStyle,
    opensMenu: Boolean = false,
    enabled: () -> Boolean = { true },
) {
    val arrow = if (opensMenu) look.menuArrow else look.arrow
    if (arrow == 0) return
    Icon(
        painter = painterResource(arrow),
        contentDescription = null,
        modifier = Modifier.padding(start = 6.dp).alphaForEnabled(enabled()),
        tint = look.arrowColor(MaterialTheme.colorScheme.outline),
    )
}

/**
 * The title and, as the second and last item of [content], a value. That is at the end if both
 * fit in one line, and below the title otherwise. Both are measured once.
 */
@Composable
internal fun TitleWithValue(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val title = measurables.first()
        val value = measurables.getOrNull(1)
        val space = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        if (value == null) {
            val placeable = title.measure(loose)
            return@Layout layout(space, placeable.height) { placeable.placeRelative(0, 0) }
        }

        val valueWidth = value.maxIntrinsicWidth(Constraints.Infinity)
        val titleWidth = title.maxIntrinsicWidth(Constraints.Infinity)
        if (titleWidth + SpaceBeforeValue.roundToPx() + valueWidth <= space) {
            val valuePlaceable = value.measure(loose)
            val titlePlaceable = title.measure(loose)
            val height = maxOf(titlePlaceable.height, valuePlaceable.height)
            layout(space, height) {
                titlePlaceable.placeRelative(0, (height - titlePlaceable.height) / 2)
                valuePlaceable.placeRelative(
                    space - valuePlaceable.width, (height - valuePlaceable.height) / 2)
            }
        } else {
            val titlePlaceable = title.measure(loose)
            val valuePlaceable = value.measure(loose)
            layout(space, titlePlaceable.height + valuePlaceable.height) {
                titlePlaceable.placeRelative(0, 0)
                valuePlaceable.placeRelative(0, titlePlaceable.height)
            }
        }
    }
}
