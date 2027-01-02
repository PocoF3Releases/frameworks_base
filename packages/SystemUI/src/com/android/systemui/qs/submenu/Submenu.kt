/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.content.Intent
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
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

    /** Asked in place of everything else, null for nothing to ask. */
    val question: SubmenuQuestion?
        get() = null

    val sections: List<SubmenuSection>
        get() = emptyList()

    /** A line in place of the list or above it, like "Wi-Fi is off". */
    val notice: String?
        get() = null

    /** A text that explains something below everything else. */
    val footer: String?
        get() = null

    /** What the button says, null for "More settings". */
    val action: String?
        get() = null

    fun onToggle(isChecked: Boolean) {}

    fun onRowClick(row: SubmenuRow) {}

    /** The button or the switch at the end of [row]. */
    fun onRowTrailingClick(row: SubmenuRow) {}

    /** The slider of [row] is at [value], for good if [isFinished]. */
    fun onRowSlide(row: SubmenuRow, value: Float, isFinished: Boolean) {}

    /** The button at the bottom. */
    fun onAction()

    /** Keeps the submenu up to date, and runs as long as it is open. */
    suspend fun activate() {}
}

/** Rows that belong together. */
@Immutable
data class SubmenuSection(
    val key: String,
    val rows: List<SubmenuRow>,
    val title: String? = null,
    /** Whether more rows are looked for, which its title shows, also while there are none yet. */
    val isLoading: Boolean = false,
) {
    val isShown: Boolean
        get() = rows.isNotEmpty() || (isLoading && title != null)
}

@Immutable
data class SubmenuRow(
    /** Tells the row from all others of the submenu. */
    val key: String,
    val title: String,
    val summary: String? = null,
    val icon: Icon? = null,
    /** The signal from 0 to 4 of a Wi-Fi network, which the style draws in place of [icon]. */
    val wifiLevel: Int? = null,
    /** The tile with the same icon, which a style can have one of its own for. */
    val tileSpec: String? = null,
    /** Whether it is connected or on, which every style makes stand out. */
    val isActive: Boolean = false,
    val isEnabled: Boolean = true,
    /** Whether a tap on the row does something else than its switch. */
    val isClickable: Boolean = true,
    val trailing: SubmenuTrailing? = null,
    /** What a tap does, for TalkBack. */
    val clickLabel: String? = null,
    /** A slider, which has the title and [trailing] above it. */
    val slider: SubmenuSlider? = null,
)

@Immutable
data class SubmenuSlider(
    val value: Float,
    val range: ClosedFloatingPointRange<Float>,
    /** What it is for, for TalkBack. */
    val label: String,
    val icon: Icon,
    val tileSpec: String? = null,
    val isEnabled: Boolean = true,
    /** Whether the submenu is about nothing else, so that it can be as large as it gets. */
    val isLarge: Boolean = false,
    val haptics: SliderHapticsViewModel.Factory? = null,
)

/** Something to confirm, with both answers as buttons. */
@Immutable
data class SubmenuQuestion(
    val title: String,
    val message: String,
    val cancel: String,
    val confirm: String,
    val onCancel: () -> Unit,
    val onConfirm: () -> Unit,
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
