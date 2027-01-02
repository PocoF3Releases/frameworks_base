/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.style

import android.content.res.Resources
import androidx.annotation.ColorInt
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.android.systemui.qs.panels.shared.model.ModularQsStyle
import com.android.systemui.shade.ui.ShadeColors
import kotlin.math.roundToInt

/**
 * What a style has around the cards of the shade: a dark backdrop over the whole screen in the
 * place of a panel, the sizes of the header, and a footer that stays at the bottom. All sizes are
 * in dp. The stock shade has no frame, which is null everywhere.
 *
 * What lies right on it is white in both themes, as the backdrop is dark in both. Quick Settings
 * have a frame too, which comes with the style of their panel.
 */
enum class ShadeFrame(
    val style: SystemStyle,
    /** The space at the sides of the cards. */
    val cardMargin: Int,
    /** The space at the sides of the header. */
    val headerMargin: Int,
    /** The space between the header and the first card. */
    val cardsTop: Int,
    /** The space between the footer and the lower edge of the screen. */
    val footerBottom: Int,
    /**
     * Whether the cards are dark in the light theme too, as the material of ColorOS is. One UI and
     * HyperOS have light cards then, in the shade, on the lock screen and over an app.
     */
    val hasDarkCards: Boolean,
    /** The name of a group of notifications, such as the silent ones. */
    val section: ShadeLabel,
    /** The line that is there without notifications. */
    val empty: ShadeLabel,
    /** What lies on the dimmed blur, in the light and in the dark theme. */
    private val lightBackdrop: Long,
    private val darkBackdrop: Long,
    /** What takes the place of the blur where there is none. */
    private val solidBackdrop: Long,
) {
    COLOR_OS(
        SystemStyle.COLOR_OS,
        cardMargin = 16,
        headerMargin = 24,
        cardsTop = 9,
        footerBottom = 32,
        hasDarkCards = true,
        section = ShadeLabel(size = 24f, weight = 600, start = 4),
        empty = ShadeLabel(size = 16f, weight = 500, alpha = .3f),
        lightBackdrop = 0x00000000,
        darkBackdrop = 0x00000000,
        solidBackdrop = 0xFF1A1A1A,
    ),
    // One UI brings the colors of the blur into a range from 34, or 40 in the light theme. This
    // lifts the black of the dimmed blur to the same values.
    ONE_UI(
        SystemStyle.ONE_UI,
        cardMargin = 14,
        headerMargin = 26,
        // The header has the rest, as its button is larger than it looks.
        cardsTop = 1,
        footerBottom = 6,
        hasDarkCards = false,
        section = ShadeLabel(size = 13f, weight = 600, height = 40, start = 14),
        empty = ShadeLabel(size = 17f, weight = 400, alpha = .7f),
        lightBackdrop = 0x3CAAAAAA,
        darkBackdrop = 0x33AAAAAA,
        solidBackdrop = 0xFF252525,
    ),
    HYPER_OS(
        SystemStyle.HYPER_OS,
        cardMargin = 14,
        headerMargin = 28,
        cardsTop = 16,
        footerBottom = 40,
        hasDarkCards = false,
        section = ShadeLabel(size = 18f, weight = 400, start = 12),
        empty = ShadeLabel(size = 15f, weight = 400, alpha = .4f),
        lightBackdrop = 0xAD262626,
        darkBackdrop = 0xAD262626,
        solidBackdrop = 0xFF1B1B1B,
    );

    /** The color of the backdrop, over the dimmed blur or, if not [isBlurred], instead of it. */
    @ColorInt
    fun backdrop(isBlurred: Boolean, isNight: Boolean): Int =
        when {
            !isBlurred -> solidBackdrop
            isNight -> darkBackdrop
            else -> lightBackdrop
        }.toInt()

    /** [cardMargin] in pixels. */
    fun cardMarginPx(resources: Resources): Int =
        (cardMargin * resources.displayMetrics.density).roundToInt()

    /**
     * The space below the footer in dp, which has to end above a navigation bar that is
     * [navigationBar] dp high.
     */
    fun footerSpace(navigationBar: Float): Float =
        maxOf(footerBottom.toFloat(), navigationBar + FOOTER_ABOVE_BAR)

    companion object {
        @VisibleForTesting const val FOOTER_ABOVE_BAR = 4f

        /** The frame of [style], null for the stock shade. */
        @JvmStatic
        fun of(style: SystemStyle): ShadeFrame? = entries.firstOrNull { it.style == style }

        /** The frame of a Quick Settings panel, null for one on the panel of the system. */
        fun of(style: ModularQsStyle?): ShadeFrame? =
            entries.firstOrNull { it.style.value == style?.settingValue }
    }
}

/**
 * A light text. Its [size] is in sp, and [height] in dp, or 0 for that of the stock look. The text
 * begins [start] dp from the edge of the cards.
 */
class ShadeLabel(
    val size: Float,
    val weight: Int,
    val alpha: Float = 1f,
    val height: Int = 0,
    val start: Int = 0,
)

/** The frame that the shade has now, null for the stock one. */
@Composable fun rememberShadeFrame(): ShadeFrame? = ShadeFrame.of(rememberShadeStyle())

/** The frame that Quick Settings have now, null for a panel of the system. */
@Composable
fun rememberQsPanelFrame(): ShadeFrame? =
    ShadeFrame.of(ShadeColors.qsPanelStyle(LocalContext.current))
