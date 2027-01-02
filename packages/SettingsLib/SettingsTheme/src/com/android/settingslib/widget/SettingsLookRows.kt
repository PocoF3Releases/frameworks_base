/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.VisibleForTesting
import androidx.preference.DialogPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.look.SettingsLookFont
import com.android.settingslib.widget.theme.R
import kotlin.math.ceil

/** Draws the rows of a list in a [SettingsLook]. Nothing changes here with the stock look. */
object SettingsLookRows {

    /**
     * The background that the look of [context] has in place of the [stock] one, such as
     * [R.drawable.settingslib_round_background_top]. The line below the row of [preference] starts
     * at its text.
     */
    @JvmStatic
    @JvmOverloads
    @DrawableRes
    fun backgroundFor(
        context: Context,
        @DrawableRes stock: Int,
        preference: Preference? = null,
    ): Int {
        if (SettingsLook.of(context) == SettingsLook.STOCK) return stock
        val hasIcon =
            preference != null &&
                preference !is TitleAtStartMixin &&
                (preference.icon != null || preference.isIconSpaceReserved)
        return when (stock) {
            R.drawable.settingslib_round_background -> R.drawable.settingslib_look_background
            R.drawable.settingslib_round_background_top ->
                if (hasIcon) R.drawable.settingslib_look_background_top_icon
                else R.drawable.settingslib_look_background_top
            R.drawable.settingslib_round_background_center ->
                if (hasIcon) R.drawable.settingslib_look_background_center_icon
                else R.drawable.settingslib_look_background_center
            R.drawable.settingslib_round_background_bottom ->
                R.drawable.settingslib_look_background_bottom
            R.drawable.settingslib_round_background_selected ->
                R.drawable.settingslib_look_background_selected
            R.drawable.settingslib_round_background_top_selected ->
                R.drawable.settingslib_look_background_top_selected
            R.drawable.settingslib_round_background_center_selected ->
                R.drawable.settingslib_look_background_center_selected
            R.drawable.settingslib_round_background_bottom_selected ->
                R.drawable.settingslib_look_background_bottom_selected
            R.drawable.settingslib_round_background_highlighted ->
                R.drawable.settingslib_look_background_highlighted
            R.drawable.settingslib_round_background_top_highlighted ->
                R.drawable.settingslib_look_background_top_highlighted
            R.drawable.settingslib_round_background_center_highlighted ->
                R.drawable.settingslib_look_background_center_highlighted
            R.drawable.settingslib_round_background_bottom_highlighted ->
                R.drawable.settingslib_look_background_bottom_highlighted
            else -> stock
        }
    }

    /**
     * Gives a new [row] the sizes of the look. Only what has the size of the stock look changes, so
     * a layout with sizes of its own keeps them. All are lower limits: large text still grows a row.
     */
    @JvmStatic
    fun adapt(row: View) {
        val context = row.context
        if (SettingsLook.of(context) == SettingsLook.STOCK) return
        if (row is DrawableStateLayout) restoreBackground(row)

        val stockHeight = row.pixels(R.dimen.settingslib_expressive_space_large3)
        val height =
            SettingsLook.sizeOf(context, LookR.attr.settingsLookRowMinHeight, stockHeight)
        if (row.minimumHeight == stockHeight) row.minimumHeight = height
        if (row is ViewGroup) {
            for (i in 0 until row.childCount) {
                val child = row.getChildAt(i)
                if (child.minimumHeight == stockHeight) child.minimumHeight = height
            }
        }

        val stockPadding = row.pixels(R.dimen.settingslib_expressive_space_small1)
        val padding =
            SettingsLook.sizeOf(context, LookR.attr.settingsLookRowPaddingVertical, stockPadding)
        (row.findViewById<View>(android.R.id.title)?.parent as? View)?.let {
            if (it.paddingTop == stockPadding && it.paddingBottom == stockPadding) {
                it.setPaddingRelative(it.paddingStart, padding, it.paddingEnd, padding)
            }
        }

        adaptIcon(row)
        addEnd(row)
        row.findViewById<View>(android.R.id.widget_frame)?.let {
            val space = SettingsLook.sizeOf(context, LookR.attr.settingsLookWidgetMarginEnd, 0)
            it.setPaddingRelative(
                it.paddingStart, it.paddingTop, it.paddingEnd + space, it.paddingBottom)
        }
        SettingsLookParts.applyTo(row)
        SettingsLookFont.applyTo(row)
    }

    /**
     * Gives a [row] that knows its place in the card the background of the look. The rows of a card
     * touch each other, so only the first and the last one may have corners.
     */
    internal fun restoreBackground(row: View) {
        val background =
            row.getTag(R.id.settingslib_look_background) as? Drawable
                ?: row.context.getDrawable(R.drawable.settingslib_look_background_stateful)!!.also {
                    row.setTag(R.id.settingslib_look_background, it)
                }
        if (row.background !== background) row.background = background
    }

    private fun adaptIcon(row: View) {
        val context = row.context
        val stockIcon = row.pixels(R.dimen.settingslib_expressive_space_medium3)
        val stockGap = row.pixels(R.dimen.settingslib_expressive_space_extrasmall6)
        val icon = SettingsLook.sizeOf(context, LookR.attr.settingsLookIconSize, stockIcon)
        val gap = iconSpaceOf(context) - icon
        val frame: View =
            row.findViewById(androidx.preference.R.id.icon_frame)
                ?: row.findViewById(android.R.id.icon_frame)
                ?: return
        if (frame.minimumWidth != stockIcon) return
        frame.minimumWidth = icon
        frame.minimumHeight = icon
        val params = row.findViewById<View>(android.R.id.icon)?.layoutParams
        if (params != null && params.width == stockIcon && params.height == stockIcon) {
            params.width = icon
            params.height = icon
        }
        // The space after the icon belongs to it, or to the text on the first page.
        val margins = frame.layoutParams as? ViewGroup.MarginLayoutParams
        val text = row.findViewById<View>(android.R.id.title)?.parent as? View
        if (margins != null && margins.marginEnd == stockGap) {
            margins.marginEnd = gap
        } else if (text != null && text.paddingStart == stockGap) {
            text.setPaddingRelative(gap, text.paddingTop, text.paddingEnd, text.paddingBottom)
        }
    }

    /** From the start of an icon to the text after it. */
    private fun iconSpaceOf(context: Context): Int =
        SettingsLook.sizeOf(context, LookR.attr.settingsLookIconSpace, 0)

    /** Gives a row with a title and a summary the place for a value and an arrow at its end. */
    private fun addEnd(row: View) {
        val context = row.context
        if (!SettingsLook.has(context, LookR.attr.settingsLookValueAtEnd)) return
        val text = row.findViewById<View>(android.R.id.title)?.parent as? View ?: return
        val line = text.parent as? LinearLayout ?: return
        val isPlain = line.orientation == LinearLayout.HORIZONTAL &&
            (text.layoutParams as LinearLayout.LayoutParams).weight > 0 &&
            text.findViewById<View>(android.R.id.summary) != null &&
            row.findViewById<View>(R.id.settingslib_look_row_end) == null
        if (!isPlain) return
        val end =
            LayoutInflater.from(context).inflate(R.layout.settingslib_look_row_end, line, false)
                as TextView
        end.setTextSize(
            TypedValue.COMPLEX_UNIT_PX,
            SettingsLook.sizeOf(context, LookR.attr.settingsLookValueTextSize, 0).toFloat())
        if (line === row) {
            // The padding of a row of the first page only reaches to the card.
            (end.layoutParams as LinearLayout.LayoutParams).marginEnd =
                SettingsLook.sizeOf(context, LookR.attr.settingsLookRowPadding, 0) - row.paddingEnd
        }
        line.addView(end)
    }

    /** What a row does, which its arrow shows. */
    enum class RowKind { PLAIN, PAGE, MENU }

    @VisibleForTesting
    fun kindOf(preference: Preference): RowKind =
        when {
            !preference.isSelectable -> RowKind.PLAIN
            preference is ListPreference -> RowKind.MENU
            preference is DialogPreference -> RowKind.PAGE
            preference.fragment != null || preference.intent != null -> RowKind.PAGE
            else -> RowKind.PLAIN
        }

    /**
     * Draws the [row] of [preference] after it was bound. Its summary moves to the end if that has
     * the space for it, and stays below the title otherwise. With [mayWrap] it has two lines there,
     * on a page that is a list of values.
     */
    @JvmStatic
    @JvmOverloads
    fun bind(row: View, preference: Preference, mayWrap: Boolean = false) {
        if (SettingsLook.of(row.context) == SettingsLook.STOCK) return
        if (preference is PreferenceCategory) bindCategory(row, preference)
        val summary = row.findViewById<TextView>(android.R.id.summary) ?: return
        val kind = kindOf(preference)
        if (kind == RowKind.MENU && SettingsLook.of(row.context) == SettingsLook.ONE_UI) {
            // One UI shows what is chosen below the title, in the color of a link.
            summary.setTextColor(
                row.context.getColorStateList(R.color.settingslib_look_accent_text))
        }
        showEnd(row, kind, summary, mayWrap)
    }

    /** A category without a title is only the gap between two cards. */
    private fun bindCategory(row: View, category: PreferenceCategory) {
        val title = row.findViewById<View>(android.R.id.title)?.parent as? View ?: return
        val context = row.context
        val isGap = category.title.isNullOrEmpty() && category.summary.isNullOrEmpty()
        val top =
            if (isGap) LookR.attr.settingsLookGroupGap else LookR.attr.settingsLookSectionPaddingTop
        title.setPaddingRelative(
            title.paddingStart,
            SettingsLook.sizeOf(context, top, 0),
            title.paddingEnd,
            if (isGap) 0
            else SettingsLook.sizeOf(context, LookR.attr.settingsLookSectionPaddingBottom, 0),
        )
    }

    /**
     * The same for a row of the first page. There all rows open a page and have one line. One UI
     * has no value at the end, so a state of the phone stays below the title there.
     */
    @JvmStatic
    fun bindFirstPage(row: View, isDescription: Boolean) {
        val summary = row.findViewById<TextView>(android.R.id.summary) ?: return
        if (SettingsLook.of(row.context) == SettingsLook.STOCK) return
        val hides = isDescription && summary.visibility == View.VISIBLE
        // What a page is about is not written there. A long press and TalkBack still tell it.
        row.tooltipText = if (hides) summary.text else null
        if (hides) summary.visibility = View.GONE
        showEnd(row, RowKind.PAGE, summary, mayWrap = true)
    }

    private fun showEnd(row: View, kind: RowKind, summary: TextView, mayWrap: Boolean) {
        val end = row.findViewById<TextView>(R.id.settingslib_look_row_end) ?: return
        val title = row.findViewById<TextView>(android.R.id.title)
        val widget = row.findViewById<View>(android.R.id.widget_frame)
        end.visibility = View.GONE
        if (title == null || (widget != null && widget.visibility == View.VISIBLE)) return

        val context = row.context
        val arrow = when (kind) {
            RowKind.PLAIN -> 0
            RowKind.PAGE -> SettingsLook.drawableOf(context, LookR.attr.settingsLookArrow)
            RowKind.MENU -> SettingsLook.drawableOf(context, LookR.attr.settingsLookMenuArrow)
        }
        end.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, arrow, 0)
        val value = summary.text
        val width =
            // A text with links is no value.
            if (summary.visibility != View.VISIBLE || summary.movementMethod != null) 0
            else widthOfValue(row, title, end, value, mayWrap)
        if (width > 0) {
            end.text = value
            end.contentDescription = summary.contentDescription
            // A value that fits into one line takes what it needs, the title has the rest.
            val isOneLine = width >= end.paint.measureText(value, 0, value.length)
            end.maxLines = if (isOneLine) 1 else LINES_OF_LONG_VALUE
            end.maxWidth = if (isOneLine) Int.MAX_VALUE else width + end.arrowSpace()
            summary.visibility = View.GONE
        } else {
            end.text = null
            end.contentDescription = null
        }
        if (width > 0 || arrow != 0) end.visibility = View.VISIBLE
    }

    /** How wide [value] can be beside the [title], or 0 if it does not fit there. */
    private fun widthOfValue(
        row: View,
        title: TextView,
        end: TextView,
        value: CharSequence,
        mayWrap: Boolean,
    ): Int {
        if (value.isBlank() || value.contains('\n')) return 0
        val context = row.context
        val icon =
            row.findViewById<View>(androidx.preference.R.id.icon_frame)
                ?: row.findViewById(android.R.id.icon_frame)
        val page =
            context.resources.configuration.screenWidthDp * context.resources.displayMetrics.density
        val space = page -
            2 * SettingsLook.sizeOf(context, LookR.attr.settingsLookRowPadding, 0) -
            (if (icon != null && icon.visibility != View.GONE) iconSpaceOf(context) else 0) -
            end.arrowSpace() - row.pixels(R.dimen.settingslib_expressive_space_small1)
        val titleWidth = title.paint.measureText(title.text, 0, title.text.length)
        val valueWidth = end.paint.measureText(value, 0, value.length)
        return fit(space, titleWidth, valueWidth, mayWrap)
    }

    /** The width for a value of [value] pixels beside a title of [title] pixels in [space]. */
    @VisibleForTesting
    fun fit(space: Float, title: Float, value: Float, mayWrap: Boolean): Int {
        if (title + value <= space) return ceil(value).toInt()
        if (!mayWrap) return 0
        val width = (space - title).coerceAtLeast(space * MIN_SHARE_OF_VALUE)
        // Words do not fill their lines, so a value of two lines needs some more than half.
        return if (value <= width * LINES_OF_VALUE) width.toInt() else 0
    }

    /** What the arrow takes of the width of this value. */
    private fun TextView.arrowSpace(): Int =
        compoundDrawablesRelative[2]?.let { it.intrinsicWidth + compoundDrawablePadding } ?: 0

    /** A long value may have one line more than it was given the width for. */
    private const val LINES_OF_LONG_VALUE = 3
    private const val MIN_SHARE_OF_VALUE = 0.45f
    private const val LINES_OF_VALUE = 1.7f

    private fun View.pixels(dimen: Int): Int = resources.getDimensionPixelSize(dimen)
}
