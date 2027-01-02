/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams.MATCH_PARENT
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.appcompat.widget.AlertDialogLayout
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLookFont
import com.android.settingslib.widget.theme.R

/**
 * The content of an alert dialog of AppCompat in a look. It does what a theme cannot: it moves the
 * window to the bottom of a phone, and puts the title and a short message in the middle. The
 * dialogs of the system itself get the same from com.android.internal.app.AlertDialogStyle.
 */
@SuppressLint("RestrictedApi")
class SettingsLookDialogLayout
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : AlertDialogLayout(context, attrs) {

    private val isCentered = resolve(LookR.attr.settingsLookDialogCentered)
    private val isAtBottom = resolve(LookR.attr.settingsLookDialogAtBottom)

    private fun resolve(@AttrRes attr: Int): Boolean {
        val value = TypedValue()
        return context.theme.resolveAttribute(attr, value, true) && value.data != 0
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (isCentered && findViewById<View>(android.R.id.icon)?.visibility != View.VISIBLE) {
            findViewById<TextView>(R.id.alertTitle)?.textAlignment = TEXT_ALIGNMENT_CENTER
        }
        SettingsLookFont.applyTo(this)
        if (isAtBottom) moveToBottom()
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (!isCentered) return
        val message = findViewById<TextView>(android.R.id.message) ?: return
        message.gravity = if (message.lineCount > 1) Gravity.START else Gravity.CENTER_HORIZONTAL
    }

    private fun moveToBottom() {
        // From here on the other systems have their dialogs in the middle too.
        if (resources.configuration.smallestScreenWidthDp >= TABLET_WIDTH_DP) return
        val params = rootView.layoutParams as? WindowManager.LayoutParams ?: return
        if (params.width == MATCH_PARENT && params.height == MATCH_PARENT) return
        // Another dialog has a place of its own.
        if (params.gravity != Gravity.NO_GRAVITY && params.gravity != Gravity.CENTER) return
        params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        params.windowAnimations = android.R.style.Animation_InputMethod
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // The keyboard would cover the buttons.
            params.fitInsetsTypes = params.fitInsetsTypes or WindowInsets.Type.ime()
        }
        context.getSystemService(WindowManager::class.java).updateViewLayout(rootView, params)
    }

    private companion object {
        const val TABLET_WIDTH_DP = 600
    }
}
