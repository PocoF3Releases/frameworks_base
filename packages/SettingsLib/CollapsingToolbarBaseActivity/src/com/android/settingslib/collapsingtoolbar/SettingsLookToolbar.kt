/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.collapsingtoolbar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Toolbar
import androidx.annotation.AttrRes
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.look.SettingsLookFont
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout

/** Gives a page the title of a look: large at first, and small in the bar after scrolling. */
object SettingsLookToolbar {
    // How far the large title is from the content below it, which each look has about the same.
    private const val TITLE_MARGIN_BOTTOM_DP = 14
    private const val BAR_TEXT_WEIGHT = 600
    private const val SCRIM_PART = 0.8f

    /**
     * Applies the look to [collapsing] in [appBar]. A page that is too low for a large title keeps
     * the size of the stock look and starts with the small one.
     */
    @JvmStatic
    fun applyTo(collapsing: CollapsingToolbarLayout, appBar: AppBarLayout?) {
        val context = collapsing.context
        if (SettingsLook.of(context) == SettingsLook.STOCK) return
        applyTexts(collapsing)

        collapsing.setContentScrimColor(
            SettingsLook.colorOf(context, LookR.attr.settingsLookPageColor, 0))
        val height = SettingsLook.headerHeightOf(context)
        if (height > 0) {
            collapsing.layoutParams = collapsing.layoutParams.apply {
                this.height = height
            }
            collapsing.scrimVisibleHeightTrigger = (height * SCRIM_PART).toInt()
            appBar?.setExpanded(true, false /* animate */)
        }
    }

    @SuppressLint("RestrictedApi")
    private fun applyTexts(collapsing: CollapsingToolbarLayout) {
        val context = collapsing.context
        val font =
            SettingsLookFont.familyOf(context)?.let { Typeface.create(it, Typeface.NORMAL) }
        val density = context.resources.displayMetrics.density
        val margin = context.size(LookR.attr.settingsLookHeaderMargin)
        collapsing.setExpandedTitleTextSize(
            context.size(LookR.attr.settingsLookHeaderTextSize).toFloat())
        collapsing.setExpandedTitleTypeface(
            (font ?: collapsing.expandedTitleTypeface).withWeight(
                SettingsLook.numberOf(context, LookR.attr.settingsLookHeaderTextWeight, 400f)
                    .toInt()))
        collapsing.expandedTitleMarginStart = margin
        collapsing.expandedTitleMarginEnd = margin
        collapsing.expandedTitleMarginBottom = (TITLE_MARGIN_BOTTOM_DP * density).toInt()
        if (SettingsLook.has(context, LookR.attr.settingsLookHeaderCentered)) {
            collapsing.expandedTitleGravity = Gravity.CENTER
        }

        collapsing.setCollapsedTitleTextSize(
            context.size(LookR.attr.settingsLookBarTextSize).toFloat())
        collapsing.setCollapsedTitleTypeface(
            (font ?: collapsing.collapsedTitleTypeface).withWeight(BAR_TEXT_WEIGHT))
        if (SettingsLook.has(context, LookR.attr.settingsLookBarTextCentered)) {
            collapsing.collapsedTitleGravity = Gravity.CENTER
            centerBetweenButtons(collapsing.findViewById(R.id.action_bar))
        }
    }

    /** Keeps the same space free at the end that the back arrow takes at the start. */
    private fun centerBetweenButtons(toolbar: Toolbar?) {
        toolbar?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val isRtl = toolbar.layoutDirection == View.LAYOUT_DIRECTION_RTL
            val back =
                (0 until toolbar.childCount)
                    .map(toolbar::getChildAt)
                    .firstOrNull { it.contentDescription == toolbar.navigationContentDescription }
            val margin =
                when {
                    toolbar.navigationIcon == null || back == null -> 0
                    isRtl -> toolbar.width - back.left
                    else -> back.right
                }
            if (toolbar.titleMarginEnd != margin) toolbar.post { toolbar.titleMarginEnd = margin }
        }
    }

    private fun Context.size(@AttrRes attr: Int): Int = SettingsLook.sizeOf(this, attr, 0)

    private fun Typeface.withWeight(weight: Int): Typeface =
        Typeface.create(this, weight, false /* italic */)
}
