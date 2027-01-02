/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.domain.interactor

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.shared.settings.data.repository.SecureSettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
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

    companion object {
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
