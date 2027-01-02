/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.spa.framework.theme

import android.content.Context
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.DrawableRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.look.SettingsLookFont

/** The sizes of a [SettingsLook] for Compose, taken from the theme of the activity. */
@Immutable
class SettingsLookStyle private constructor(context: Context) {
    val corner = dimension(context, LookR.attr.settingsLookCorner)
    val sideMargin = dimension(context, LookR.attr.settingsLookSideMargin)
    val groupGap = dimension(context, LookR.attr.settingsLookGroupGap)
    /** From the edge of a card to the content of a row, and to the line between two rows. */
    val rowPadding = dimension(context, LookR.attr.settingsLookRowPadding) - sideMargin
    val dividerInset = dimension(context, LookR.attr.settingsLookDividerInset) - sideMargin
    val rowPaddingVertical = dimension(context, LookR.attr.settingsLookRowPaddingVertical)
    val rowMinHeight = dimension(context, LookR.attr.settingsLookRowMinHeight)
    val iconSize = dimension(context, LookR.attr.settingsLookIconSize)

    /** From the start of an icon to the text after it. */
    val iconSpace = dimension(context, LookR.attr.settingsLookIconSpace)
    val dividerHeight = dimension(context, LookR.attr.settingsLookDividerHeight)
    val switchWidth = dimension(context, LookR.attr.settingsLookSwitchWidth)
    val switchHeight = dimension(context, LookR.attr.settingsLookSwitchHeight)
    val switchThumb = dimension(context, LookR.attr.settingsLookSwitchThumb)
    val switchInset = dimension(context, LookR.attr.settingsLookSwitchInset)
    val cardShape = RoundedCornerShape(corner)
    /** The name of the font, or null for that of the system. */
    val font = SettingsLookFont.familyOf(context)
    private val rowTextSize = textSize(context, LookR.attr.settingsLookRowTextSize)
    private val rowLineHeight = textSize(context, LookR.attr.settingsLookRowLineHeight)
    private val summaryLineHeight = textSize(context, LookR.attr.settingsLookSummaryLineHeight)
    private val rowTextWeight = weight(context, LookR.attr.settingsLookRowTextWeight)
    private val summaryTextSize = textSize(context, LookR.attr.settingsLookSummaryTextSize)
    val sectionTextSize = textSize(context, LookR.attr.settingsLookSectionTextSize)
    val sectionTextWeight = weight(context, LookR.attr.settingsLookSectionTextWeight)
    val sectionPadding = dimension(context, LookR.attr.settingsLookSectionPadding)
    val sectionPaddingTop = dimension(context, LookR.attr.settingsLookSectionPaddingTop)
    val sectionPaddingBottom = dimension(context, LookR.attr.settingsLookSectionPaddingBottom)

    /** Whether a short summary is at the end of its row. */
    val isValueAtEnd = SettingsLook.has(context, LookR.attr.settingsLookValueAtEnd)

    /** The drawables at the end of a row that opens a page or a list, and the one to go back. */
    @DrawableRes val arrow = SettingsLook.drawableOf(context, LookR.attr.settingsLookArrow)
    @DrawableRes val menuArrow = SettingsLook.drawableOf(context, LookR.attr.settingsLookMenuArrow)
    @DrawableRes val backArrow = SettingsLook.drawableOf(context, LookR.attr.settingsLookBackArrow)

    /** The height of the bar with the large title, or 0 for a page that starts with a small one. */
    val headerHeight =
        (SettingsLook.headerHeightOf(context) / context.resources.displayMetrics.density).dp
    /** Whether the page starts with the large title, and not only shows it when pulled down. */
    val startsWithHeader =
        headerHeight > 0.dp && SettingsLook.has(context, LookR.attr.settingsLookHeaderOnAllPages)
    val headerTextSize = textSize(context, LookR.attr.settingsLookHeaderTextSize)
    val headerTextWeight = weight(context, LookR.attr.settingsLookHeaderTextWeight)
    val headerMargin = dimension(context, LookR.attr.settingsLookHeaderMargin)
    val isHeaderCentered = SettingsLook.has(context, LookR.attr.settingsLookHeaderCentered)
    val barTextSize = textSize(context, LookR.attr.settingsLookBarTextSize)
    val barTextWeight = weight(context, LookR.attr.settingsLookBarTextWeight)
    val barTextStart = dimension(context, LookR.attr.settingsLookBarTextStart)
    val backStart = dimension(context, LookR.attr.settingsLookBackStart)
    val isBackOnCircle = SettingsLook.has(context, LookR.attr.settingsLookBackOnCircle)
    val isBarTextCentered = SettingsLook.has(context, LookR.attr.settingsLookBarTextCentered)

    val sliderHeight = dimension(context, LookR.attr.settingsLookSliderHeight)
    val sliderThumb = dimension(context, LookR.attr.settingsLookSliderThumb)

    // Without the widgets of SettingsLibSettingsTheme only the grays have colors.
    private val page = color(context, LookR.attr.settingsLookPageColor)
    private val card = color(context, LookR.attr.settingsLookCardColor)
    private val dialog = color(context, LookR.attr.settingsLookDialogColor)
    private val accent = color(context, LookR.attr.settingsLookAccentColor)
    private val onAccent = color(context, LookR.attr.settingsLookOnAccentColor)
    private val track = color(context, LookR.attr.settingsLookTrackColor)
    private val secondaryText = color(context, LookR.attr.settingsLookSecondaryTextColor)
    private val sectionText = color(context, LookR.attr.settingsLookSectionTextColor)
    private val arrowTint = color(context, LookR.attr.settingsLookArrowColor)
    private val divider = color(context, LookR.attr.settingsLookDividerColor)

    val buttonShape = RoundedCornerShape(dimension(context, LookR.attr.settingsLookButtonCorner))
    val buttonHeight = dimension(context, LookR.attr.settingsLookButtonHeight)

    /** The card of the main switch while it is on, and its text. */
    val mainSwitchOnColor = color(context, LookR.attr.settingsLookMainSwitchOnColor)
    val mainSwitchOnTextColor = color(context, LookR.attr.settingsLookMainSwitchOnTextColor)

    /** The color of the line between two rows, [default] without a color of its own. */
    fun dividerColor(default: Color): Color = divider ?: default

    /** The color of the title above a card. */
    fun sectionColor(default: Color): Color = sectionText ?: default

    /** The color of an arrow at the end of a row. */
    fun arrowColor(default: Color): Color = arrowTint ?: default

    /** The color of the part of a switch or slider that is off. */
    fun trackColor(default: Color): Color = track ?: default

    /** [typography] with the sizes of the look for a row. */
    internal fun applyTo(typography: Typography): Typography =
        typography.copy(
            titleMedium =
                typography.titleMedium.copy(
                    fontSize = rowTextSize,
                    fontWeight = rowTextWeight,
                    lineHeight = rowLineHeight,
                ),
            bodyMedium =
                typography.bodyMedium.copy(
                    fontSize = summaryTextSize,
                    lineHeight = summaryLineHeight,
                ),
        )

    /** [scheme] with the page, the cards and the dialogs in the colors of the look. */
    internal fun applyTo(scheme: ColorScheme): ColorScheme =
        scheme.copy(
            surfaceContainer = page ?: scheme.surfaceContainer,
            surfaceContainerHigh = dialog ?: scheme.surfaceContainerHigh,
            surfaceBright = card ?: scheme.surfaceBright,
            primary = accent ?: scheme.primary,
            onPrimary = onAccent ?: scheme.onPrimary,
            primaryContainer = accent ?: scheme.primaryContainer,
            onPrimaryContainer = onAccent ?: scheme.onPrimaryContainer,
            onSurfaceVariant = secondaryText ?: scheme.onSurfaceVariant,
        )

    internal companion object {
        /** The style of [context], or null with the stock look. */
        fun of(context: Context): SettingsLookStyle? =
            if (SettingsLook.of(context) == SettingsLook.STOCK) null else SettingsLookStyle(context)
    }
}

/** The sizes of the dialogs, which can have another look than the pages. */
@Immutable
class SettingsLookDialogStyle private constructor(context: Context) {
    val shape = RoundedCornerShape(dimension(context, LookR.attr.settingsLookDialogCorner))
    val margin = dimension(context, LookR.attr.settingsLookDialogMargin)
    val titleSize = textSize(context, LookR.attr.settingsLookDialogTitleSize)
    val buttonSize = textSize(context, LookR.attr.settingsLookDialogButtonSize)
    val buttonShape =
        RoundedCornerShape(dimension(context, LookR.attr.settingsLookDialogButtonCorner))
    val buttonHeight = dimension(context, LookR.attr.settingsLookDialogButtonHeight)

    /** Whether the main button is filled with the accent color, all with gray, or none. */
    val buttons =
        Buttons.entries[
            SettingsLook.numberOf(context, LookR.attr.settingsLookDialogButtons, 0f).toInt()]
    val buttonSpacing = dimension(context, LookR.attr.settingsLookDialogButtonSpacing)
    val maxButtonsInRow =
        resolve(context, LookR.attr.settingsLookDialogButtonsInRow)?.data ?: Int.MAX_VALUE
    val isCentered = isTrue(context, LookR.attr.settingsLookDialogCentered)

    /** Large screens have their dialogs in the middle in every look. */
    val isAtBottom =
        isTrue(context, LookR.attr.settingsLookDialogAtBottom) &&
            context.resources.configuration.smallestScreenWidthDp < TABLET_WIDTH_DP

    /** The values of settingsLookDialogButtons, in their order. */
    enum class Buttons { FILLED, TONAL, TEXT }

    private fun isTrue(context: Context, @AttrRes attr: Int): Boolean =
        (resolve(context, attr)?.data ?: 0) != 0

    internal companion object {
        private const val TABLET_WIDTH_DP = 600

        /** The style of the dialogs of [context], or null with the stock look. */
        fun of(context: Context): SettingsLookDialogStyle? =
            if (SettingsLook.ofDialogs(context) == SettingsLook.STOCK) null
            else SettingsLookDialogStyle(context)
    }
}

private fun dimension(context: Context, @AttrRes attr: Int): Dp {
    val metrics = context.resources.displayMetrics
    val value = resolve(context, attr) ?: return 0.dp
    return (value.getDimension(metrics) / metrics.density).dp
}

/** All of them are in sp. */
private fun textSize(context: Context, @AttrRes attr: Int): TextUnit =
    resolve(context, attr)?.let { TypedValue.complexToFloat(it.data).sp } ?: TextUnit.Unspecified

private fun weight(context: Context, @AttrRes attr: Int): FontWeight =
    FontWeight(SettingsLook.numberOf(context, attr, 400f).toInt())

private fun color(context: Context, @AttrRes attr: Int): Color? {
    val value = resolve(context, attr) ?: return null
    return Color(
        if (value.resourceId != 0) context.getColor(value.resourceId) else value.data)
}

private fun resolve(context: Context, @AttrRes attr: Int): TypedValue? =
    TypedValue().takeIf { context.theme.resolveAttribute(attr, it, true) }

/** The look that the user chose for Settings, or null with the stock look. */
val LocalSettingsLook = staticCompositionLocalOf<SettingsLookStyle?> { null }

/** The look that the user chose for dialogs, or null with the stock look. */
val LocalSettingsLookDialogs = staticCompositionLocalOf<SettingsLookDialogStyle?> { null }

/** Whether a row has a line below it in a look that has lines. */
internal val LocalRowDivider = compositionLocalOf { false }

@Composable
internal fun rememberSettingsLook(): SettingsLookStyle? {
    val context = LocalContext.current
    return remember(context, LocalConfiguration.current) { SettingsLookStyle.of(context) }
}

@Composable
internal fun rememberSettingsLookDialogs(): SettingsLookDialogStyle? {
    val context = LocalContext.current
    return remember(context, LocalConfiguration.current) { SettingsLookDialogStyle.of(context) }
}

/** The line between this row and the next one. It starts at [start], where the text is. */
@Composable
internal fun Modifier.rowDivider(start: Dp, end: Dp): Modifier =
    if (LocalRowDivider.current) lookDivider(start, end) else this

/** The same for a row that is not in a category of this library. */
@Composable
fun Modifier.lookDivider(start: Dp, end: Dp): Modifier {
    val look = LocalSettingsLook.current ?: return this
    val color = look.dividerColor(MaterialTheme.colorScheme.outlineVariant)
    return drawWithContent {
        drawContent()
        val height = look.dividerHeight.toPx().coerceAtLeast(1f)
        val left = if (layoutDirection == LayoutDirection.Ltr) start else end
        drawRect(
            color = color,
            topLeft = Offset(left.toPx(), size.height - height),
            size = Size((size.width - start.toPx() - end.toPx()).coerceAtLeast(0f), height),
        )
    }
}
