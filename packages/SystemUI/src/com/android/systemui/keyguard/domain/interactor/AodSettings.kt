/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.domain.interactor

import android.graphics.Color
import android.provider.Settings.Secure
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.keyguard.shared.model.AodText
import com.android.systemui.shared.settings.data.repository.SecureSettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * What the user chose for the always-on display, for the current user. Without a choice each of them
 * is what Android does.
 */
@SysUISingleton
class AodSettings @Inject constructor(private val repository: SecureSettingsRepository) {

    /** How much black lies over the wallpaper, or null for the value of Android. */
    val wallpaperDim: Flow<Float?> =
        repository
            .intSetting(WALLPAPER_DIM, WALLPAPER_DIM_AUTO)
            .map(::wallpaperDimOf)
            .distinctUntilChanged()

    /** Whether the date and the weather are there. */
    val isDateShown: Flow<Boolean> = repository.boolSetting(SHOW_DATE, defaultValue = true)

    /** Whether the cards of At a Glance are there, such as events and the music. */
    val areCardsShown: Flow<Boolean> = repository.boolSetting(SHOW_CARDS, defaultValue = true)

    /** Whether the notifications are there as icons or as a number. */
    val areNotificationIconsShown: Flow<Boolean> =
        repository.boolSetting(SHOW_NOTIFICATION_ICONS, defaultValue = true)

    /** How large the clock is, as a part of its size on the lock screen. */
    val clockScale: Flow<Float> =
        repository.intSetting(CLOCK_SIZE, CLOCK_SIZE_RANGE.last).map(::clockScaleOf)

    /** The text of the user, or null if there is none. */
    val text: Flow<String?> =
        repository.stringSetting(TEXT, defaultValue = null).map(AodText::clean)

    /** The first and the last color of [text], which are the same without a gradient. */
    val textColors: Flow<Pair<Int, Int>> =
        combine(
            repository.intSetting(TEXT_COLOR_MODE, AodText.COLOR_WHITE),
            repository.intSetting(TEXT_COLOR, AodText.DEFAULT_COLOR),
            repository.intSetting(TEXT_GRADIENT_START, AodText.DEFAULT_START_COLOR),
            repository.intSetting(TEXT_GRADIENT_END, AodText.DEFAULT_END_COLOR),
        ) { mode, color, start, end ->
            when (mode) {
                AodText.COLOR_OWN -> color to color
                AodText.COLOR_GRADIENT -> start to end
                else -> Color.WHITE to Color.WHITE
            }
        }

    /** Whether the time of the next alarm is there. */
    val isAlarmShown: Flow<Boolean> = repository.boolSetting(SHOW_ALARM, defaultValue = false)

    /** Whether the title of the music is there, if the user also lets the lock screen show it. */
    val isMusicShown: Flow<Boolean> =
        combine(
            repository.boolSetting(SHOW_MUSIC, defaultValue = false),
            repository.boolSetting(Secure.MEDIA_CONTROLS_LOCK_SCREEN, defaultValue = true),
            repository.boolSetting(Secure.LOCK_SCREEN_SHOW_NOTIFICATIONS, defaultValue = true),
            repository.boolSetting(
                Secure.LOCK_SCREEN_ALLOW_PRIVATE_NOTIFICATIONS,
                defaultValue = false,
            ),
        ) { conditions ->
            conditions.all { it }
        }

    companion object {
        const val SHOW_MUSIC = "aod_show_music"

        const val SHOW_ALARM = "aod_show_alarm"

        const val TEXT = "aod_text"
        const val TEXT_COLOR_MODE = "aod_text_color_mode"
        const val TEXT_COLOR = "aod_text_color"
        const val TEXT_GRADIENT_START = "aod_text_gradient_start"
        const val TEXT_GRADIENT_END = "aod_text_gradient_end"

        /** In percent. Larger would light up more, and could cover what is next to the clock. */
        const val CLOCK_SIZE = "aod_clock_size"
        private val CLOCK_SIZE_RANGE = 50..100

        /** The battery level and how it charges, see KeyguardIndicationController. */
        const val SHOW_BATTERY = "aod_show_battery"
        const val SHOW_NOTIFICATION_ICONS = "aod_show_notification_icons"

        const val SHOW_CARDS = "aod_show_cards"

        /** ClockStyle reads it too, for the date of our clocks. */
        const val SHOW_DATE = "aod_show_date"

        /** In percent. */
        const val WALLPAPER_DIM = "doze_always_on_wallpaper_dim"
        const val WALLPAPER_DIM_AUTO = -1

        /** Less than Android has would light up more of the screen, and all black is no wallpaper. */
        private val WALLPAPER_DIM_RANGE = 40..95

        internal fun clockScaleOf(percent: Int): Float =
            percent.coerceIn(CLOCK_SIZE_RANGE) / 100f

        internal fun wallpaperDimOf(percent: Int): Float? =
            if (percent <= 0) null else percent.coerceIn(WALLPAPER_DIM_RANGE) / 100f
    }
}
