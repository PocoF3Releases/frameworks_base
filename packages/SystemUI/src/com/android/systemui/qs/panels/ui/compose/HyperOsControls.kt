/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.compose.animation.Expandable
import com.android.systemui.animation.Expandable as SystemUiExpandable
import com.android.systemui.compose.modifiers.sysuiResTag
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.qs.panels.shared.model.AxQsControl
import com.android.systemui.qs.panels.ui.viewmodel.toolbar.ToolbarViewModel
import com.android.systemui.res.R

/** A capsule with the surface of the tiles. Its touch target is higher than it is. */
@Composable
private fun HyperOsCapsule(
    onClick: (SystemUiExpandable) -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: ((SystemUiExpandable) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Expandable(
        color = Color.Transparent,
        shape = CircleShape,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        useModifierBasedImplementation = true,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier.modularSurface(CircleShape)
                    .clip(CircleShape)
                    .background(ModularQsColors.surface())
                    .defaultMinSize(minWidth = CapsuleMinWidth, minHeight = CapsuleMinHeight),
        ) {
            content()
        }
    }
}

@Composable
private fun HyperOsTextButton(
    text: String,
    onClick: (SystemUiExpandable) -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: ((SystemUiExpandable) -> Unit)? = null,
) {
    HyperOsCapsule(onClick, modifier, onLongClick) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = .9f),
            style =
                MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

/** Opens the editor, at the end of the panel. */
@Composable
internal fun HyperOsEditButton(viewModel: ToolbarViewModel, modifier: Modifier = Modifier) {
    val editViewModel =
        rememberViewModel("HyperOsEditButton") { viewModel.editModeButtonViewModelFactory.create() }
    if (!editViewModel.isEditButtonVisible) return
    HyperOsTextButton(
        text = stringResource(R.string.qs_edit_edit_tab),
        onClick = { editViewModel.onButtonClick() },
        // It is as far below the tiles as they are apart, not its touch target.
        modifier =
            modifier
                .offset(y = -(TouchTarget - CapsuleMinHeight) / 2)
                .sysuiResTag("qs_edit_mode_button"),
    )
}

/** The title of the editor and the button that saves. */
@Composable
internal fun HyperOsEditHeader(onDone: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(top = EditTitleTop, bottom = EditTitleBottom),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.hyperos_qs_edit_title),
            color = ModularQsColors.onPanel(),
            style =
                MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 28.sp,
                    lineHeight = 37.sp,
                    fontWeight = FontWeight.Normal,
                ),
            modifier =
                Modifier.weight(1f).padding(start = EditTitleInset).semantics { heading() },
        )
        HyperOsCapsule({ onDone() }, Modifier.sysuiResTag("qs_edit_done_button")) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = stringResource(R.string.quick_settings_done),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 17.dp, vertical = 6.dp).size(20.dp),
            )
        }
    }
}

/** The switch for the names under the tiles, which the editor shows either way. */
@Composable
internal fun HyperOsLabelSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(SwitchCardCorner)
    Row(
        modifier
            .fillMaxWidth()
            .modularCard(shape)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .defaultMinSize(minHeight = SwitchCardHeight)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.hyperos_qs_show_labels),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            // The whole card is the switch.
            onCheckedChange = null,
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor =
                        ModularQsColors.palette.addMark?.active
                            ?: MaterialTheme.colorScheme.primary,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = ModularQsColors.chip(),
                    uncheckedBorderColor = Color.Transparent,
                ),
        )
    }
}

/** The title of a part of the editor, under a line. */
@Composable
internal fun HyperOsEditTitle(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = EditTitleInset)) {
        Spacer(
            Modifier.fillMaxWidth()
                .height(1.dp)
                .background(ModularQsColors.onPanel().copy(alpha = .1f))
        )
        Text(
            text = text,
            color = ModularQsColors.onPanel(),
            style =
                MaterialTheme.typography.titleMedium.copy(
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Normal,
                ),
            modifier = Modifier.padding(top = 14.dp).semantics { heading() },
        )
    }
}

/**
 * What the panel has no button for: to take every change back, and the settings and the power menu,
 * whose tiles can be taken away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HyperOsEditActions(
    onReset: () -> Unit,
    viewModel: ToolbarViewModel,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        HyperOsTextButton(
            text = stringResource(com.android.internal.R.string.reset),
            onClick = { onReset() },
            modifier = Modifier.sysuiResTag("qs_edit_reset_button"),
        )
        viewModel.settingsButtonViewModel?.let {
            HyperOsTextButton(
                text = stringResource(checkNotNull(AxQsControl.SETTINGS.actionLabel)),
                onClick = it.onClick,
                onLongClick = it.onLongClick,
                modifier = Modifier.sysuiResTag("settings_button_container"),
            )
        }
        HyperOsTextButton(
            text = stringResource(checkNotNull(AxQsControl.POWER.actionLabel)),
            onClick = viewModel.powerButtonViewModel.onClick,
            modifier = Modifier.sysuiResTag("pm_lite"),
        )
    }
}

private val TouchTarget = 48.dp
private val CapsuleMinWidth = 55.dp
private val CapsuleMinHeight = 30.dp
/** The space between the status bar and the title of the editor, and under the title. */
private val EditTitleTop = 24.dp
private val EditTitleBottom = 20.dp
/** How much further in the titles are than the cards. */
private val EditTitleInset = 5.dp
private val SwitchCardCorner = 20.dp
private val SwitchCardHeight = 70.dp
