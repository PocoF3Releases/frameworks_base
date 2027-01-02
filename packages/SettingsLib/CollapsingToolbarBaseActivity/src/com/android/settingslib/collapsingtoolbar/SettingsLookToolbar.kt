/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.collapsingtoolbar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Toolbar
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.graphics.ColorUtils
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.look.SettingsLookFont
import com.android.settingslib.widget.theme.R as ThemeR
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout

/**
 * Gives a page the title of a look. It is large when the page opens and small in the bar after
 * scrolling, or small from the start on the inner pages of a system that has it so.
 */
object SettingsLookToolbar {
    // How far the large title is from the content below it, which each look has about the same.
    private const val TITLE_MARGIN_BOTTOM_DP = 14
    private const val SCRIM_PART = 0.8f
    private const val BACK_SIZE_DP = 48
    private const val CIRCLE_SIZE_DP = 40
    private const val SHADOW_ALPHA = 0x3C
    private const val FADE_DP = 16
    private const val FADE_MILLIS = 120L
    private const val FADE_ALPHA = 0xC0

    /**
     * Applies the look to [collapsing] in [appBar]. A page that is too low for a large title keeps
     * the size of the stock look and starts with the small one.
     */
    @JvmStatic
    @JvmOverloads
    fun applyTo(
        collapsing: CollapsingToolbarLayout,
        appBar: AppBarLayout?,
        isFirstPage: Boolean = false,
    ) {
        val context = collapsing.context
        if (SettingsLook.of(context) == SettingsLook.STOCK) return
        applyTexts(collapsing)
        collapsing.findViewById<Toolbar>(R.id.action_bar)?.let(::placeBar)

        collapsing.setContentScrimColor(
            SettingsLook.colorOf(context, LookR.attr.settingsLookPageColor, 0))
        val height = SettingsLook.headerHeightOf(context)
        if (height > 0) {
            collapsing.layoutParams = collapsing.layoutParams.apply {
                this.height = height
            }
            collapsing.scrimVisibleHeightTrigger = (height * SCRIM_PART).toInt()
        }
        val startsLarge =
            height > 0 &&
                (isFirstPage ||
                    SettingsLook.has(context, LookR.attr.settingsLookHeaderOnAllPages))
        appBar?.setExpanded(startsLarge, false /* animate */)
        if (appBar != null && !isFirstPage) addFadeBelow(appBar)
    }

    /**
     * Lets the content fade out below [appBar] where the look has that, and returns the view for
     * it. It is a still picture in the color of the page, which only appears when the content
     * begins to go below the bar. A page without a large title cannot tell that, so it has none.
     */
    @JvmStatic
    fun addFadeBelow(appBar: AppBarLayout): View? {
        val context = appBar.context
        if (SettingsLook.of(context) != SettingsLook.HYPER_OS) return null
        if (SettingsLook.headerHeightOf(context) == 0) return null
        val page = appBar.parent as? CoordinatorLayout ?: return null
        val fade = View(context)
        fade.id = ThemeR.id.settingslib_look_fade
        fade.background =
            fadeOf(
                SettingsLook.colorOf(
                    context, LookR.attr.settingsLookPageColor, Color.TRANSPARENT),
                isUpward = false,
            )
        val height = (FADE_DP * context.resources.displayMetrics.density).toInt()
        val params = CoordinatorLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)
        params.anchorId = appBar.id
        params.anchorGravity = Gravity.BOTTOM
        params.gravity = Gravity.BOTTOM
        fade.alpha = 0f
        page.addView(fade, params)
        var isShown = false
        appBar.addOnOffsetChangedListener(
            AppBarLayout.OnOffsetChangedListener { bar, offset ->
                val isSmall = bar.totalScrollRange > 0 && -offset >= bar.totalScrollRange
                if (isSmall != isShown) {
                    isShown = isSmall
                    fade.animate().alpha(if (isSmall) 1f else 0f).setDuration(FADE_MILLIS)
                }
            })
        return fade
    }

    /** From [color] to nothing, downward or [isUpward]. */
    fun fadeOf(@ColorInt color: Int, isUpward: Boolean): Drawable =
        GradientDrawable(
            if (isUpward) GradientDrawable.Orientation.BOTTOM_TOP
            else GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                color,
                ColorUtils.setAlphaComponent(color, FADE_ALPHA),
                ColorUtils.setAlphaComponent(color, 0),
            ),
        )

    @SuppressLint("RestrictedApi")
    private fun applyTexts(collapsing: CollapsingToolbarLayout) {
        val context = collapsing.context
        // The fonts of the stock titles have one weight only.
        val font = SettingsLookFont.typefaceOf(context)
        val density = context.resources.displayMetrics.density
        val margin = context.size(LookR.attr.settingsLookHeaderMargin)
        collapsing.setExpandedTitleTextSize(
            context.size(LookR.attr.settingsLookHeaderTextSize).toFloat())
        collapsing.setExpandedTitleTypeface(
            font.withWeight(
                context.weight(LookR.attr.settingsLookHeaderTextWeight)))
        collapsing.expandedTitleMarginStart = margin
        collapsing.expandedTitleMarginEnd = margin
        collapsing.expandedTitleMarginBottom = (TITLE_MARGIN_BOTTOM_DP * density).toInt()
        if (SettingsLook.has(context, LookR.attr.settingsLookHeaderCentered)) {
            collapsing.expandedTitleGravity = Gravity.CENTER
        }

        collapsing.setCollapsedTitleTextSize(
            context.size(LookR.attr.settingsLookBarTextSize).toFloat())
        collapsing.setCollapsedTitleTypeface(
            font.withWeight(
                context.weight(LookR.attr.settingsLookBarTextWeight)))
        if (SettingsLook.has(context, LookR.attr.settingsLookBarTextCentered)) {
            collapsing.collapsedTitleGravity = Gravity.CENTER
        }
    }

    /** The back arrow for a page with [context], that of the stock look if it has no other. */
    @JvmStatic
    @DrawableRes
    fun backIconOf(context: Context): Int =
        SettingsLook.drawableOf(context, LookR.attr.settingsLookBackArrow).takeIf { it != 0 }
            ?: R.drawable.settingslib_expressive_icon_back

    /** Puts the back arrow and the small title of an inner page where the look has them. */
    private fun placeBar(toolbar: Toolbar) {
        val context = toolbar.context
        val backStart = context.size(LookR.attr.settingsLookBackStart)
        (toolbar.layoutParams as? ViewGroup.MarginLayoutParams)?.marginStart = 0
        toolbar.setPaddingRelative(
            backStart, toolbar.paddingTop, toolbar.paddingEnd, toolbar.paddingBottom)
        toolbar.contentInsetStartWithNavigation = 0
        val isCentered = SettingsLook.has(context, LookR.attr.settingsLookBarTextCentered)
        if (!isCentered) {
            val back = (BACK_SIZE_DP * context.resources.displayMetrics.density).toInt()
            toolbar.titleMarginStart =
                (context.size(LookR.attr.settingsLookBarTextStart) - backStart - back)
                    .coerceAtLeast(0)
        }
        // The button of the arrow is only made when the page gets its action bar.
        var adapted: View? = null
        toolbar.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val back = findBack(toolbar)
            if (back != null && back !== adapted) {
                adapted = back
                toolbar.post { adaptBack(back) }
            }
            if (isCentered) keepCentered(toolbar, back)
        }
    }

    private fun findBack(toolbar: Toolbar): View? {
        if (toolbar.navigationIcon == null) return null
        return (0 until toolbar.childCount)
            .map(toolbar::getChildAt)
            .firstOrNull { it.contentDescription == toolbar.navigationContentDescription }
    }

    private fun adaptBack(back: View) {
        val context = back.context
        back.minimumWidth = (BACK_SIZE_DP * context.resources.displayMetrics.density).toInt()
        if (SettingsLook.has(context, LookR.attr.settingsLookBackOnCircle)) {
            back.background = circleFor(context)
        }
    }

    /** A circle in the color of a card with a soft shadow around it, which shows a touch. */
    private fun circleFor(context: Context): Drawable {
        val density = context.resources.displayMetrics.density
        val circle = (CIRCLE_SIZE_DP * density).toInt()
        val whole = (BACK_SIZE_DP * density).toInt()
        val shadow =
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = whole / 2f
                colors = intArrayOf(Color.argb(SHADOW_ALPHA, 0, 0, 0), Color.TRANSPARENT)
            }
        val card =
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(
                    SettingsLook.colorOf(context, LookR.attr.settingsLookCardColor, Color.WHITE))
            }
        val layers =
            LayerDrawable(arrayOf(shadow, card)).apply {
                setLayerSize(0, whole, whole)
                setLayerGravity(0, Gravity.CENTER)
                setLayerSize(1, circle, circle)
                setLayerGravity(1, Gravity.CENTER)
            }
        val touch =
            context.getColorStateList(
                ThemeR.color.settingslib_preference_ripple_color)
        return RippleDrawable(touch, layers, null).apply { radius = circle / 2 }
    }

    /** Keeps the same space free at the end that the back arrow takes at the start. */
    private fun keepCentered(toolbar: Toolbar, back: View?) {
        val isRtl = toolbar.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val margin =
            when {
                back == null -> 0
                isRtl -> toolbar.width - back.left
                else -> back.right
            }
        if (toolbar.titleMarginEnd != margin) toolbar.post { toolbar.titleMarginEnd = margin }
    }

    private fun Context.size(@AttrRes attr: Int): Int = SettingsLook.sizeOf(this, attr, 0)

    private fun Context.weight(@AttrRes attr: Int): Int =
        SettingsLook.numberOf(this, attr, 400f).toInt()

    private fun Typeface.withWeight(weight: Int): Typeface =
        Typeface.create(this, weight, false /* italic */)
}
