/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.domain.interactor

import com.android.systemui.clocks.ClockContrast
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.keyguard.shared.model.AodInfo
import com.android.systemui.keyguard.shared.model.AodText
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** What the user added to the always-on display, with every clock. */
@SysUISingleton
@OptIn(ExperimentalCoroutinesApi::class)
class AodInfoInteractor
@Inject
constructor(
    @Application scope: CoroutineScope,
    keyguardInteractor: KeyguardInteractor,
    private val settings: AodSettings,
) {
    /** Empty while the device does not doze, and nothing is listened to then. */
    val info: StateFlow<AodInfo> =
        keyguardInteractor.isDozing
            .flatMapLatest { isDozing -> if (isDozing) addedInfo() else flowOf(AodInfo()) }
            .stateIn(scope, SharingStarted.WhileSubscribed(), AodInfo())

    private fun addedInfo(): Flow<AodInfo> = text().map { AodInfo(it) }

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
}
