/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.domain.interactor

import com.android.systemui.kosmos.Kosmos
import com.android.systemui.kosmos.Kosmos.Fixture
import com.android.systemui.kosmos.applicationCoroutineScope
import com.android.systemui.statusbar.policy.fakeNextAlarmController
import com.android.systemui.util.time.fakeSystemClock

val Kosmos.aodInfoInteractor by Fixture {
    AodInfoInteractor(
        scope = applicationCoroutineScope,
        keyguardInteractor = keyguardInteractor,
        settings = aodSettings,
        nextAlarmController = fakeNextAlarmController,
        systemClock = fakeSystemClock,
    )
}
