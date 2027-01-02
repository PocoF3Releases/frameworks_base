/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.style

import android.content.Context
import android.content.res.Resources
import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.annotation.VisibleForTesting
import kotlin.math.roundToInt

/**
 * The look of the notification cards and the heads-ups: their sizes and their own fill, which
 * takes the place of the colors of the wallpaper.
 *
 * Glass is the stronger choice. Where Liquid Glass or the ColorOS shade draws a card, the card has
 * their material, and only the corners and the spaces come from here. While the notifications lie in
 * a pile, its corners and spaces go before the ones here.
 *
 * The styles are kept, as they are needed while the stack is laid out.
 * [com.android.systemui.qs.shared.style.NotificationGlass] reads them again before it tells the
 * notifications that their look has changed, so that all of them change in one go.
 */
object NotificationCardStyle {
    /** What lies behind a card. */
    enum class Place {
        /** The blurred shade. */
        SHADE,
        /** The wallpaper of the lock screen, which the card blurs. */
        LOCK_SCREEN,
        /** An app, which the heads-up blurs. */
        HEADS_UP,
        /** Something that is not blurred, so that the card has to cover it. */
        SOLID,
    }

    private class Look(
        val corner: Int,
        val headsUpCorner: Int,
        val gap: Int,
        /** The space between the notifications of an open group, 0 for one that stays as it is. */
        val groupGap: Int = 0,
        val groupCorner: Int = 0,
        /** The app icon, or the small icon with its circle. */
        val iconSize: Int,
        /** The fills in the light and in the dark theme, in the order of [Place]. */
        val light: LongArray,
        val dark: LongArray,
    )

    private val colorOs =
        Look(
            corner = 16,
            headsUpCorner = 16,
            gap = 9,
            iconSize = 32,
            light = longArrayOf(0xCCFFFFFF, 0xCCFFFFFF, 0xCCFFFFFF, 0xFFFFFFFF),
            dark = longArrayOf(0xCC333333, 0xCC333333, 0xCC333333, 0xFF333333),
        )

    private val oneUi =
        Look(
            corner = 36,
            headsUpCorner = 36,
            gap = 8,
            groupGap = 6,
            groupCorner = 36,
            iconSize = 44,
            // One UI has no fill for a heads-up, but brings the colors of its blur into a narrow
            // range. Over our blur these fills come close to that.
            light = longArrayOf(0xB3FFFFFF, 0xEBFAFAFF, 0xA6FCFCFF, 0xFFFCFCFF),
            dark = longArrayOf(0x4D000000, 0xCC010102, 0xA6262628, 0xFF2C2D31),
        )

    private val hyperOs =
        Look(
            corner = 24,
            headsUpCorner = 24,
            gap = 8,
            iconSize = 38,
            light = longArrayOf(0xF3FAFAFA, 0xF3FAFAFA, 0xF3FAFAFA, 0xFFFAFAFA),
            dark = longArrayOf(0xF7171717, 0xF7171717, 0xF7171717, 0xFF171717),
        )

    /**
     * A card of HyperOS in the shade, which is see-through glass on the backdrop of its frame. In the
     * light theme it is bright enough for dark text on the darkest backdrop.
     */
    private const val HYPER_OS_GLASS = 0x1FFFFFFF
    /** The same of ColorOS, which is dark in both themes. */
    private const val COLOR_OS_GLASS = 0x1FFFFFFF
    private const val HYPER_OS_GLASS_LIGHT = 0xB3FFFFFF.toInt()

    private const val LIGHT_HEADS_UP_EDGE = 0x14000000
    private const val DARK_HEADS_UP_EDGE = 0x1FFFFFFF

    private var isRead = false

    /** The style of the cards in the shade and on the lock screen. */
    @JvmStatic
    @Volatile
    var cards = SystemStyle.STOCK
        private set

    /** The style of a notification that pops up over an app. */
    @JvmStatic
    @Volatile
    var headsUp = SystemStyle.STOCK
        private set

    /**
     * The style of what is around the cards in the shade, see [SystemStyles.shade]. It says
     * whether the cards are always dark, wherever they are: they have one look at a time.
     */
    @JvmStatic
    @Volatile
    var shade = SystemStyle.STOCK
        private set

    /** Reads the styles unless they are known. */
    @JvmStatic
    fun start(context: Context) {
        if (!isRead) update(context)
    }

    /** Reads the styles of the current user again, and returns whether one has changed. */
    @JvmStatic
    fun update(context: Context): Boolean {
        val oldCards = cards
        val oldHeadsUp = headsUp
        val oldShade = shade
        set(
            cards = SystemStyle.of(context, SystemStyle.Part.NOTIFICATION_CARDS),
            headsUp = SystemStyle.of(context, SystemStyle.Part.HEADS_UP),
            shade = SystemStyles.readShade(context),
        )
        return cards != oldCards || headsUp != oldHeadsUp || shade != oldShade
    }

    @VisibleForTesting
    @JvmOverloads
    fun set(cards: SystemStyle, headsUp: SystemStyle, shade: SystemStyle = SystemStyle.STOCK) {
        isRead = true
        this.shade = shade
        this.cards = cards
        this.headsUp = headsUp
    }

    /** Whether the cards have a look of their own. */
    @JvmStatic
    fun hasCards(): Boolean = cards != SystemStyle.STOCK

    /** Whether the heads-ups have a look of their own. */
    @JvmStatic
    fun hasHeadsUp(): Boolean = headsUp != SystemStyle.STOCK

    /** Whether the cards are dark in the light theme too. */
    @JvmStatic
    fun isAlwaysDark(context: Context): Boolean {
        start(context)
        return ShadeFrame.of(shade)?.hasDarkCards == true
    }

    /** Whether a card that rests in the shade is see-through glass with a lit rim. */
    @JvmStatic
    fun hasGlassInShade(): Boolean =
        cards == shade && (cards == SystemStyle.HYPER_OS || cards == SystemStyle.COLOR_OS)

    /** Whether the button to expand a card is only an arrow, without a pill behind it. */
    @JvmStatic
    fun hasPlainExpandButton(): Boolean =
        cards == SystemStyle.ONE_UI || cards == SystemStyle.COLOR_OS

    private fun look(style: SystemStyle): Look? =
        when (style) {
            SystemStyle.STOCK -> null
            SystemStyle.COLOR_OS -> colorOs
            SystemStyle.ONE_UI -> oneUi
            SystemStyle.HYPER_OS -> hyperOs
        }

    /** The radius of the corners in pixels, or [default] for the stock look. */
    @JvmStatic
    fun cornerRadius(resources: Resources, isHeadsUp: Boolean, default: Int): Int {
        val look = look(if (isHeadsUp) headsUp else cards) ?: return default
        return resources.px(if (isHeadsUp) look.headsUpCorner else look.corner)
    }

    /** The space between two cards in pixels, or [default] for the stock look. */
    @JvmStatic
    fun gap(resources: Resources, default: Int): Int =
        look(cards)?.let { resources.px(it.gap) } ?: default

    /** The space between the notifications of an open group, or [default] for the stock one. */
    @JvmStatic
    fun groupGap(resources: Resources, default: Int): Int =
        look(cards)?.takeIf { it.groupGap > 0 }?.let { resources.px(it.groupGap) } ?: default

    /** The corners between the notifications of an open group, as a part of those of the card. */
    @JvmStatic
    fun groupRoundness(): Float =
        look(cards)?.let { it.groupCorner.toFloat() / it.corner } ?: 0f

    /** The size of the icon at the start of a card in pixels, or [default] for the stock look. */
    @JvmStatic
    fun iconSize(resources: Resources, default: Int): Int =
        look(cards)?.let { resources.px(it.iconSize) } ?: default

    /** The fill of a card, or [default] for the stock look. */
    @JvmStatic
    @ColorInt
    fun fill(isHeadsUp: Boolean, place: Place, isNight: Boolean, @ColorInt default: Int): Int {
        val look = look(if (isHeadsUp) headsUp else cards) ?: return default
        if (!isHeadsUp && place == Place.SHADE && hasGlassInShade()) {
            return when {
                cards == SystemStyle.COLOR_OS -> COLOR_OS_GLASS
                isNight -> HYPER_OS_GLASS
                else -> HYPER_OS_GLASS_LIGHT
            }
        }
        return (if (isNight) look.dark else look.light)[place.ordinal].toInt()
    }

    /** The line around a heads-up that is not glass, clear for the stock look. */
    @JvmStatic
    @ColorInt
    fun headsUpEdge(isNight: Boolean): Int =
        when {
            !hasHeadsUp() -> Color.TRANSPARENT
            isNight -> DARK_HEADS_UP_EDGE
            else -> LIGHT_HEADS_UP_EDGE
        }

    private fun Resources.px(dp: Int): Int = (dp * displayMetrics.density).roundToInt()
}
