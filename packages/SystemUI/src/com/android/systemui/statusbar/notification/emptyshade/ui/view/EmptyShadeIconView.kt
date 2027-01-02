/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.statusbar.notification.emptyshade.ui.view

import android.annotation.ColorInt
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.android.systemui.animation.LaunchableView
import com.android.systemui.animation.LaunchableViewDelegate
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.res.R
import com.android.systemui.statusbar.notification.emptyshade.ui.shared.flag.ShowIconInEmptyShade
import com.android.systemui.statusbar.notification.row.StackScrollerDecorView
import com.android.systemui.statusbar.notification.shared.EmptyShadeInCompose
import com.android.systemui.statusbar.notification.stack.ExpandableViewState
import com.android.systemui.style.NotificationCardStyle
import com.android.systemui.style.ShadeFrame
import com.android.systemui.style.ShadeLabelView
import com.android.systemui.style.SystemStyle

/**
 * View representing the content in the notification shade when there are no notifications.
 *
 * This is forked from EmptyShadeView, and replaces that view when [ShowIconInEmptyShade] is
 * enabled.
 *
 * TODO: b/388472403 - This should be renamed to EmptyShadeView when the flag is inlined.
 */
class EmptyShadeIconView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    StackScrollerDecorView(context, attrs), LaunchableView {

    init {
        EmptyShadeInCompose.assertInLegacyMode()
    }

    private lateinit var textView: TextView
    private lateinit var iconView: ImageView
    private lateinit var styledText: ShadeLabelView

    private var message: String? = null

    private val launchableViewDelegate =
        LaunchableViewDelegate(this) { visibility: Int? -> super.setVisibility(visibility!!) }

    override fun onFinishInflate() {
        /* Check if */ ShowIconInEmptyShade.isUnexpectedlyInLegacyMode()
        super.onFinishInflate()
        textView = findViewById(R.id.text)
        iconView = findViewById(R.id.icon)
        styledText = ShadeLabelView(textView)
    }

    override fun setVisibility(visibility: Int) {
        launchableViewDelegate.setVisibility(visibility)
    }

    override fun setShouldBlockVisibilityChanges(block: Boolean) {
        launchableViewDelegate.setShouldBlockVisibilityChanges(block)
    }

    override fun findContentView(): View {
        return findViewById(R.id.content)
    }

    override fun findSecondaryView(): View? {
        return null
    }

    fun setText(text: String) {
        message = text
        updateText()
    }

    private fun updateText() {
        val message = message ?: return
        val isStockLine = message == context.getString(R.string.caught_up_shade_text)
        textView.text =
            if (isStockLine && NotificationCardStyle.shade != SystemStyle.STOCK) {
                context.getString(R.string.empty_shade_text)
            } else {
                message
            }
    }

    fun setIcon(icon: Icon) {
        val drawable =
            when (icon) {
                is Icon.Loaded -> icon.drawable.mutate()
                is Icon.Resource -> context.getDrawable(icon.resId)
            }
        iconView.setImageDrawable(drawable)
    }

    /** Update view color. */
    fun setContentColor(@ColorInt color: Int) {
        textView.setTextColor(color)
        iconView.setColorFilter(color)
        // The systems that the shade can look like have a plain line without an icon.
        val frame = ShadeFrame.of(NotificationCardStyle.shade)
        iconView.visibility = if (frame == null) View.VISIBLE else View.GONE
        styledText.update(frame, frame?.empty)
        updateText()
    }

    public override fun createExpandableViewState(): ExpandableViewState {
        return EmptyShadeViewState()
    }

    inner class EmptyShadeViewState : ExpandableViewState() {
        override fun applyToView(view: View) {
            super.applyToView(view)
            if (view is EmptyShadeIconView) {
                view.setContentVisibleAnimated(view.isVisible)
            }
        }
    }
}
