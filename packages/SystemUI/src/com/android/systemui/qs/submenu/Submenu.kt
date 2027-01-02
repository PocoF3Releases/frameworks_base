/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.content.Intent
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.statusbar.phone.SystemUIDialog

/**
 * What a submenu of Quick Settings shows, for every style that draws it. It is read while
 * composing, so what changes has to be snapshot state.
 */
interface Submenu {
    val title: String

    /** The switch next to the title, null for none. */
    val toggle: SubmenuTrailing.Toggle?
        get() = null

    val sections: List<SubmenuSection>
        get() = emptyList()

    /** A line in place of the list or above it, like "Wi-Fi is off". */
    val notice: String?
        get() = null

    /** Content of its own in place of the [sections]. */
    val content: (@Composable () -> Unit)?
        get() = null

    fun onToggle(isChecked: Boolean) {}

    fun onRowClick(row: SubmenuRow) {}

    /** The button or the switch at the end of [row]. */
    fun onRowTrailingClick(row: SubmenuRow) {}

    fun onMoreSettings()

    /** Keeps the submenu up to date, and runs as long as it is open. */
    suspend fun activate() {}
}

/** Rows that belong together. */
@Immutable
data class SubmenuSection(val key: String, val rows: List<SubmenuRow>, val title: String? = null)

@Immutable
data class SubmenuRow(
    /** Tells the row from all others of the submenu. */
    val key: String,
    val title: String,
    val summary: String? = null,
    val icon: Icon? = null,
    /** Whether it is connected or on, which every style makes stand out. */
    val isActive: Boolean = false,
    val isEnabled: Boolean = true,
    /** Whether a tap on the row does something else than its switch. */
    val isClickable: Boolean = true,
    val trailing: SubmenuTrailing? = null,
    /** What a tap does, for TalkBack. */
    val clickLabel: String? = null,
)

/** What is at the end of a row. */
@Immutable
sealed interface SubmenuTrailing {
    /** Needs a password. */
    data object Lock : SubmenuTrailing

    data class Button(@DrawableRes val icon: Int, val label: String) : SubmenuTrailing

    data class Toggle(val isChecked: Boolean, val isEnabled: Boolean = true) : SubmenuTrailing
}

/** The dialog around a submenu, for what has to leave it. */
class SubmenuHost(private val activityStarter: ActivityStarter) {
    lateinit var dialog: SystemUIDialog
        internal set

    val view: View
        get() = checkNotNull(dialog.window).decorView

    /** From any thread. */
    fun dismiss() {
        dialog.context.mainExecutor.execute { dialog.dismiss() }
    }

    /** Opens [intent] in place of the submenu, after the device was unlocked if it has to be. */
    fun startActivity(intent: Intent) {
        // The lock screen asks for the PIN below the dialog.
        dialog.context.mainExecutor.execute {
            dialog.dismiss()
            activityStarter.postStartActivityDismissingKeyguard(intent, /* delay= */ 0)
        }
    }
}
