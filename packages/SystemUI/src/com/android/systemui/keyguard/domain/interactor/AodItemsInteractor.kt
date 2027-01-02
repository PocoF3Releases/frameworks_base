/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.domain.interactor

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** What of the lock screen is left out while the device dozes. */
@SysUISingleton
class AodItemsInteractor
@Inject
constructor(
    @Application private val scope: CoroutineScope,
    private val keyguardInteractor: KeyguardInteractor,
    settings: AodSettings,
) {
    /** The date and the weather next to the clock of Google, and the weather of ours. */
    val isDateHidden: StateFlow<Boolean> = hiddenUnless(settings.isDateShown)

    /** The cards of At a Glance, which only Google's clock has. */
    val areCardsHidden: StateFlow<Boolean> = hiddenUnless(settings.areCardsShown)

    /** How much smaller the clock is than on the lock screen. */
    val clockScale: StateFlow<Float> =
        combine(keyguardInteractor.isDozing, settings.clockScale) { isDozing, scale ->
                if (isDozing) scale else 1f
            }
            .stateIn(scope, SharingStarted.Eagerly, 1f)

    private fun hiddenUnless(isShown: Flow<Boolean>): StateFlow<Boolean> =
        combine(keyguardInteractor.isDozing, isShown) { isDozing, isShown ->
                isDozing && !isShown
            }
            .stateIn(scope, SharingStarted.Eagerly, false)
}
