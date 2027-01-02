/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget

import android.os.Bundle
import android.view.View
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.LifecycleOwner
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.look.SettingsLookController
import com.android.settingslib.look.SettingsLookFont
import com.android.settingslib.widget.theme.R

/** Gives an activity with lists of preferences the look that the user chose, and its dialogs. */
class SettingsLookActivityController(private val fragmentActivity: FragmentActivity) :
    SettingsLookController(
        fragmentActivity,
        R.style.ThemeOverlay_SettingsLook_Widgets,
        R.style.ThemeOverlay_SettingsLook_Dialogs,
    ) {

    override fun onCreate(owner: LifecycleOwner) {
        if (SettingsLook.of(fragmentActivity) != SettingsLook.STOCK) {
            fragmentActivity.supportFragmentManager.registerFragmentLifecycleCallbacks(
                Fonts, true /* recursive */)
        }
    }

    /** Draws what a fragment shows in the font of the look. */
    private object Fonts : FragmentManager.FragmentLifecycleCallbacks() {
        override fun onFragmentViewCreated(
            manager: FragmentManager, fragment: Fragment, view: View, savedInstanceState: Bundle?,
        ) {
            // Pages with a layout of their own. The rows of a list get it when they are made.
            SettingsLookFont.applyTo(view)
        }

        override fun onFragmentStarted(manager: FragmentManager, fragment: Fragment) {
            val window = (fragment as? DialogFragment)?.dialog?.window ?: return
            SettingsLookFont.applyTo(window.decorView)
        }
    }
}
