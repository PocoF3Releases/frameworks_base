/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import com.android.systemui.qs.tiles.dialog.CastDetailsContent
import com.android.systemui.qs.tiles.dialog.CastDetailsViewModel

/** The devices to cast to, or the one in use. The list is the one of the details of AOSP. */
internal class CastSubmenu(
    private val host: SubmenuHost,
    private val details: CastDetailsViewModel,
) : Submenu {
    override val title: String
        get() = details.title

    override val content: @Composable () -> Unit = { CastDetailsContent(details) }

    override fun onMoreSettings() = host.startActivity(Intent(Settings.ACTION_CAST_SETTINGS))
}
