/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.domain.interactor

import com.android.systemui.kosmos.Kosmos
import com.android.systemui.kosmos.Kosmos.Fixture
import com.android.systemui.kosmos.applicationCoroutineScope

val Kosmos.aodItemsInteractor by Fixture {
    AodItemsInteractor(
        scope = applicationCoroutineScope,
        keyguardInteractor = keyguardInteractor,
        settings = aodSettings,
    )
}
