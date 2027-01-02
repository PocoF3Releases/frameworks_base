/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.domain.interactor

import android.text.format.DateUtils
import com.android.systemui.clocks.ClockContrast
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.keyguard.shared.model.AodInfo
import com.android.systemui.keyguard.shared.model.AodText
import com.android.systemui.media.MediaSessionManager
import com.android.systemui.statusbar.policy.NextAlarmController
import com.android.systemui.util.time.SystemClock
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/** What the user added to the always-on display, with every clock. */
@SysUISingleton
@OptIn(ExperimentalCoroutinesApi::class)
class AodInfoInteractor
@Inject
constructor(
    @Application scope: CoroutineScope,
    private val keyguardInteractor: KeyguardInteractor,
    private val settings: AodSettings,
    private val nextAlarmController: NextAlarmController,
    private val systemClock: SystemClock,
) {
    /** Empty while the device does not doze, and nothing is listened to then. */
    val info: StateFlow<AodInfo> =
        keyguardInteractor.isDozing
            .flatMapLatest { isDozing -> if (isDozing) addedInfo() else flowOf(AodInfo()) }
            .stateIn(scope, SharingStarted.WhileSubscribed(), AodInfo())

    private fun addedInfo(): Flow<AodInfo> = combine(text(), alarmTime(), music(), ::AodInfo)

    private fun text(): Flow<AodText?> =
        combine(settings.text, settings.textColors) { text, (start, end) ->
            text?.let {
                AodText(
                    it,
                    ClockContrast.onAlwaysOnDisplay(start),
                    ClockContrast.onAlwaysOnDisplay(end),
                )
            }
        }

    /** The tick of each minute takes an alarm in when it gets near, and away when it is over. */
    private fun alarmTime(): Flow<Long?> =
        settings.isAlarmShown
            .flatMapLatest { isShown ->
                if (isShown) {
                    combine(nextAlarmTime(), keyguardInteractor.dozeTimeTick) { time, _ ->
                        time?.takeIf { isNear(it, systemClock.currentTimeMillis()) }
                    }
                } else {
                    flowOf(null)
                }
            }
            .distinctUntilChanged()

    private fun nextAlarmTime(): Flow<Long?> = conflatedCallbackFlow {
        val callback =
            NextAlarmController.NextAlarmChangeCallback { alarm -> trySend(alarm?.triggerTime) }
        nextAlarmController.addCallback(callback)
        awaitClose { nextAlarmController.removeCallback(callback) }
    }

    private fun music(): Flow<String?> =
        settings.isMusicShown
            .flatMapLatest { isShown -> if (isShown) playingMusic() else flowOf(null) }
            .distinctUntilChanged()

    private fun playingMusic(): Flow<String?> = conflatedCallbackFlow {
        // Told on a background thread, one after the other.
        val listener =
            object : MediaSessionManager.MediaDataListener {
                override fun onPlaybackStateChanged(state: Int) = update()

                override fun onMetadataChanged(track: String, artist: String) = update()

                private fun update() {
                    val manager = MediaSessionManager.get()
                    trySend(musicOf(manager.isMediaPlaying, manager.trackTitle, manager.artist))
                }
            }
        MediaSessionManager.get().addListener(listener)
        awaitClose { MediaSessionManager.get().removeListener(listener) }
    }

    companion object {
        /** What [MediaSessionManager] has for a title or an artist that an app does not tell. */
        private const val UNKNOWN = "Unknown"

        internal fun musicOf(isPlaying: Boolean, title: String, artist: String): String? {
            if (!isPlaying) return null
            return listOf(title, artist)
                .filter { it.isNotBlank() && it != UNKNOWN }
                .joinToString(" · ")
                .ifEmpty { null }
        }

        /** Later ones would need the day too. */
        private const val ALARM_RANGE = DateUtils.DAY_IN_MILLIS

        internal fun isNear(alarmTime: Long, now: Long): Boolean =
            alarmTime in now..<now + ALARM_RANGE
    }
}
