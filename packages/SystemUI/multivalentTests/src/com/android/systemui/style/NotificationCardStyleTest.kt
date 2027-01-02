/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.style

import android.content.res.Resources
import android.graphics.Color
import android.provider.Settings
import android.util.DisplayMetrics
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.internal.graphics.ColorUtils
import com.android.systemui.SysuiTestCase
import com.android.systemui.statusbar.notification.stack.ColorOsPileStyle
import com.android.systemui.style.NotificationCardStyle.Place
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@SmallTest
@RunWith(AndroidJUnit4::class)
class NotificationCardStyleTest : SysuiTestCase() {
    private val resources =
        mock<Resources> { on { displayMetrics } doReturn DisplayMetrics().apply { density = 2f } }

    @Before
    fun setUp() {
        for (key in KEYS) Settings.Secure.putString(mContext.contentResolver, key, null)
        NotificationCardStyle.update(mContext)
    }

    @After
    fun tearDown() {
        NotificationCardStyle.set(SystemStyle.STOCK, SystemStyle.STOCK)
    }

    private fun put(key: String, value: Int) {
        Settings.Secure.putInt(mContext.contentResolver, key, value)
        NotificationCardStyle.update(mContext)
    }

    @Test
    fun unset_isTheStockLook() {
        assertThat(NotificationCardStyle.hasCards()).isFalse()
        assertThat(NotificationCardStyle.hasHeadsUp()).isFalse()
        assertThat(ColorOsPileStyle.isSeparate).isFalse()
        for (isHeadsUp in listOf(false, true)) {
            assertThat(NotificationCardStyle.cornerRadius(resources, isHeadsUp, 77)).isEqualTo(77)
            for (place in Place.entries) {
                assertThat(NotificationCardStyle.fill(isHeadsUp, place, true, 5)).isEqualTo(5)
                assertThat(NotificationCardStyle.fill(isHeadsUp, place, false, 5)).isEqualTo(5)
            }
        }
        assertThat(NotificationCardStyle.gap(resources, 4)).isEqualTo(4)
        assertThat(NotificationCardStyle.groupGap(resources, 1)).isEqualTo(1)
        assertThat(NotificationCardStyle.groupRoundness()).isEqualTo(0f)
        assertThat(NotificationCardStyle.iconSize(resources, 80)).isEqualTo(80)
        assertThat(NotificationCardStyle.headsUpEdge(true)).isEqualTo(Color.TRANSPARENT)
    }

    @Test
    fun systemStyle_isFollowedByBoth() {
        put("system_style", 8)
        assertThat(NotificationCardStyle.cards).isEqualTo(SystemStyle.HYPER_OS)
        assertThat(NotificationCardStyle.headsUp).isEqualTo(SystemStyle.HYPER_OS)
    }

    @Test
    fun ownStyle_goesBeforeTheSystemStyle() {
        put("system_style", 7)
        put("notification_card_style", 0)
        put("heads_up_card_style", 2)
        assertThat(NotificationCardStyle.cards).isEqualTo(SystemStyle.STOCK)
        assertThat(NotificationCardStyle.headsUp).isEqualTo(SystemStyle.COLOR_OS)
    }

    @Test
    fun sizes() {
        NotificationCardStyle.set(SystemStyle.COLOR_OS, SystemStyle.HYPER_OS)
        assertThat(NotificationCardStyle.cornerRadius(resources, false, 1)).isEqualTo(32)
        assertThat(NotificationCardStyle.cornerRadius(resources, true, 1)).isEqualTo(48)
        assertThat(NotificationCardStyle.gap(resources, 1)).isEqualTo(18)
        assertThat(NotificationCardStyle.iconSize(resources, 80)).isEqualTo(64)
        assertThat(NotificationCardStyle.groupGap(resources, 1)).isEqualTo(1)
        NotificationCardStyle.set(SystemStyle.ONE_UI, SystemStyle.STOCK)
        assertThat(NotificationCardStyle.cornerRadius(resources, false, 1)).isEqualTo(72)
        assertThat(NotificationCardStyle.groupGap(resources, 1)).isEqualTo(12)
        assertThat(NotificationCardStyle.groupRoundness()).isEqualTo(1f)
        assertThat(NotificationCardStyle.headsUpEdge(false)).isEqualTo(Color.TRANSPARENT)
    }

    @Test
    fun shadeWithoutAFrame_leavesTheCardsAsTheyAre() {
        for (style in SystemStyle.entries) {
            NotificationCardStyle.set(style, style)
            assertThat(NotificationCardStyle.isAlwaysDark(mContext)).isFalse()
            assertThat(NotificationCardStyle.hasGlassInShade()).isFalse()
        }
    }

    @Test
    fun frameOfTheShade_onlyThatOfColorOsKeepsTheCardsDark() {
        for (style in SystemStyle.entries) {
            NotificationCardStyle.set(SystemStyle.STOCK, SystemStyle.STOCK, shade = style)
            assertThat(NotificationCardStyle.isAlwaysDark(mContext))
                .isEqualTo(style == SystemStyle.COLOR_OS)
        }
    }

    @Test
    fun expandButton_isPlainOnColorOsAndOneUi() {
        for (style in SystemStyle.entries) {
            NotificationCardStyle.set(cards = style, headsUp = SystemStyle.STOCK)
            assertThat(NotificationCardStyle.hasPlainExpandButton())
                .isEqualTo(style == SystemStyle.COLOR_OS || style == SystemStyle.ONE_UI)
        }
    }

    @Test
    fun lightCards_onTheBackdropOfTheirFrame_keepDarkTextReadable() {
        for (style in listOf(SystemStyle.ONE_UI, SystemStyle.HYPER_OS)) {
            NotificationCardStyle.set(style, style, style)
            val card = NotificationCardStyle.fill(false, Place.SHADE, isNight = false, 0)
            val backdrop = ShadeFrame.of(style)!!.backdrop(isBlurred = true, isNight = false)
            // A black app under the backdrop
            val behind = ColorUtils.compositeColors(backdrop, Color.BLACK)
            val background = ColorUtils.compositeColors(card, behind)
            assertThat(ColorUtils.calculateContrast(Color.BLACK, background)).isAtLeast(4.5)
        }
    }

    @Test
    fun cardsOfHyperOs_areGlassOnlyInTheShadeWithTheirFrame() {
        NotificationCardStyle.set(SystemStyle.HYPER_OS, SystemStyle.HYPER_OS)
        val card = NotificationCardStyle.fill(false, Place.SHADE, true, 0)
        NotificationCardStyle.set(SystemStyle.HYPER_OS, SystemStyle.HYPER_OS, SystemStyle.ONE_UI)
        assertThat(NotificationCardStyle.fill(false, Place.SHADE, true, 0)).isEqualTo(card)
        NotificationCardStyle.set(SystemStyle.HYPER_OS, SystemStyle.HYPER_OS, SystemStyle.HYPER_OS)
        val glass = NotificationCardStyle.fill(false, Place.SHADE, true, 0)
        assertThat(Color.alpha(glass)).isLessThan(Color.alpha(card))
        for (place in Place.entries - Place.SHADE) {
            assertThat(Color.alpha(NotificationCardStyle.fill(false, place, true, 0)))
                .isGreaterThan(200)
        }
        assertThat(Color.alpha(NotificationCardStyle.fill(true, Place.SHADE, true, 0)))
            .isGreaterThan(200)
    }

    @Test
    fun solidFill_coversWhatIsBehind() {
        for (style in SystemStyle.entries - SystemStyle.STOCK) {
            NotificationCardStyle.set(style, style)
            for (isNight in listOf(false, true)) {
                val fill = NotificationCardStyle.fill(false, Place.SOLID, isNight, 0)
                assertThat(Color.alpha(fill)).isEqualTo(255)
            }
        }
    }

    private companion object {
        val KEYS = SystemStyle.Part.entries.map { it.setting } + SystemStyle.SETTING
    }
}
