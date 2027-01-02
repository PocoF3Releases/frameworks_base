/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.systemui.res.R
import com.android.systemui.statusbar.policy.ui.dialog.viewmodel.ModeTileViewModel
import com.android.systemui.statusbar.policy.ui.dialog.viewmodel.ModesDialogViewModel

/** Do Not Disturb and the other modes, to turn them on and off. */
internal class ModesSubmenu(
    private val host: SubmenuHost,
    private val viewModel: ModesDialogViewModel,
    private val openSettings: () -> Unit,
) : Submenu {
    private var modes by mutableStateOf(emptyList<ModeTileViewModel>())

    override val title: String
        get() = host.dialog.context.getString(R.string.zen_modes_dialog_title)

    override val sections: List<SubmenuSection>
        get() = modesSections(modes)

    override fun onRowClick(row: SubmenuRow) {
        modes.find { it.id == row.key }?.onClick?.invoke()
    }

    override fun onRowTrailingClick(row: SubmenuRow) {
        modes.find { it.id == row.key }?.onLongClick?.invoke()
    }

    override fun onMoreSettings() = openSettings()

    override suspend fun activate() {
        viewModel.tiles.collect { modes = it }
    }
}

/** What is on stays where it is, as the modes keep their order in the dialog too. */
internal fun modesSections(modes: List<ModeTileViewModel>): List<SubmenuSection> =
    listOf(
        SubmenuSection(
            key = "modes",
            rows =
                modes.map {
                    SubmenuRow(
                        key = it.id,
                        title = it.text,
                        summary = it.subtext,
                        icon = it.icon,
                        isActive = it.enabled,
                        trailing =
                            SubmenuTrailing.Button(
                                icon = R.drawable.ic_settings_24dp,
                                label = it.onLongClickLabel,
                            ),
                    )
                },
        )
    )
