/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget

import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.look.SettingsLookFont
import com.android.settingslib.widget.theme.R

/**
 * Moves the dialogs of a page to the bottom in a look that has them there, and gives their buttons
 * the same width. The theme gives dialogs their corner, colors and the space to the edge, but it
 * cannot place a window or a button.
 */
internal object SettingsLookDialogs : FragmentManager.FragmentLifecycleCallbacks() {
    // From here on the other systems have their dialogs in the middle too.
    private const val TABLET_WIDTH_DP = 600
    private const val MAX_WIDTH_DP = 400
    private const val BUTTON_GAP_DP = 4

    // The main one comes first.
    private val BUTTONS =
        listOf(
            DialogInterface.BUTTON_POSITIVE,
            DialogInterface.BUTTON_NEGATIVE,
            DialogInterface.BUTTON_NEUTRAL,
        )

    /** Whether the theme of [context] has its dialogs at the bottom. */
    fun areAtBottom(context: Context): Boolean =
        SettingsLook.has(context, LookR.attr.settingsLookDialogAtBottom) &&
            context.resources.configuration.smallestScreenWidthDp < TABLET_WIDTH_DP

    override fun onFragmentViewCreated(
        manager: FragmentManager, fragment: Fragment, view: View, savedInstanceState: Bundle?,
    ) {
        // Pages with a layout of their own. The rows of a list get it when they are made.
        SettingsLookFont.applyTo(view)
    }

    override fun onFragmentStarted(manager: FragmentManager, fragment: Fragment) {
        val dialog = (fragment as? DialogFragment)?.dialog ?: return
        // Others, such as a sheet or a page without a frame, have a place of their own.
        if (dialog !is AlertDialog && dialog !is android.app.AlertDialog) return
        val window = dialog.window ?: return
        if (areAtBottom(window.context)) moveToBottom(window)
        alignTitle(window)
        SettingsLookFont.applyTo(window.decorView)
        val buttons = BUTTONS.map { id ->
            if (dialog is AlertDialog) dialog.getButton(id)
            else (dialog as android.app.AlertDialog).getButton(id)
        }
        arrangeButtons(main = buttons.first(), buttons.filterNotNull())
    }

    private fun alignTitle(window: Window) {
        if (!SettingsLook.has(window.context, LookR.attr.settingsLookDialogCentered)) return
        // A title beside an icon stays there.
        val icon = window.findViewById<View>(android.R.id.icon)
        if (icon != null && icon.visibility == View.VISIBLE) return
        val title =
            window.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)
                ?: window.findViewById(
                    window.context.resources.getIdentifier("alertTitle", "id", "android"))
        title?.textAlignment = View.TEXT_ALIGNMENT_CENTER
    }

    /** Puts [buttons] side by side with the same width, unless one of them is too long for that. */
    private fun arrangeButtons(main: Button?, buttons: List<Button>) {
        val shown = buttons.filter { it.visibility == View.VISIBLE }
        val bar = shown.firstOrNull()?.parent as? LinearLayout ?: return
        val context = bar.context
        if (SettingsLook.has(context, LookR.attr.settingsLookDialogButtonFilled)) {
            for (button in shown) {
                val isMain = button === main
                button.setBackgroundResource(
                    if (isMain) R.drawable.settingslib_look_button_filled
                    else R.drawable.settingslib_look_button_tonal)
                button.setTextColor(
                    context.getColorStateList(
                        if (isMain) R.color.settingslib_look_on_accent_text
                        else R.color.settingslib_text_color_primary))
            }
        }
        if (bar.orientation != LinearLayout.HORIZONTAL) return
        // How wide the dialog is, is only known after its first layout.
        if (bar.width > 0) shareSpace(bar, shown)
        else bar.addOnLayoutChangeListener(
            object : View.OnLayoutChangeListener {
                override fun onLayoutChange(
                    view: View,
                    left: Int, top: Int, right: Int, bottom: Int,
                    oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int,
                ) {
                    if (left == right) return
                    bar.removeOnLayoutChangeListener(this)
                    bar.post { shareSpace(bar, shown) }
                }
            })
    }

    private fun shareSpace(bar: LinearLayout, shown: List<Button>) {
        val gap = (BUTTON_GAP_DP * bar.resources.displayMetrics.density).toInt()
        val share = (bar.width - bar.paddingStart - bar.paddingEnd) / shown.size - 2 * gap
        val isTooLong = shown.any {
            it.paint.measureText(it.text, 0, it.text.length) + it.paddingStart + it.paddingEnd >
                share
        }
        if (isTooLong) return
        for (i in 0 until bar.childCount) {
            val child = bar.getChildAt(i)
            // An invisible space keeps the buttons at the end in the stock look.
            if (child !in shown) child.visibility = View.GONE
        }
        for (button in shown) {
            button.layoutParams =
                (button.layoutParams as LinearLayout.LayoutParams).apply {
                    width = 0
                    weight = 1f
                    marginStart = gap
                    marginEnd = gap
                }
        }
    }

    private fun moveToBottom(window: Window) {
        if (window.attributes.width == WindowManager.LayoutParams.MATCH_PARENT) return
        val metrics = window.context.resources.displayMetrics
        val width = minOf(metrics.widthPixels, (MAX_WIDTH_DP * metrics.density).toInt())
        window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
        window.setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
    }
}
