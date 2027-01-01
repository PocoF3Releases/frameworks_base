/*
 * Copyright (C) 2026 RisingOS Revived Android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.synkaeon.scene.shade

import android.provider.Settings
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.shared.settings.data.repository.SecureSettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * "Quick Settings on lockscreen" for the scene container. When the user turns it off
 * ([Settings.Secure.ENABLE_LOCKSCREEN_QUICK_SETTINGS] = 0), neither shade can be opened while
 * the device is securely locked. Scene navigation enforces this setting centrally.
 */
@SysUISingleton
class LockscreenQuickSettingsInteractor
@Inject
constructor(
    @Application applicationScope: CoroutineScope,
    secureSettingsRepository: SecureSettingsRepository,
) {
    val isAllowed: StateFlow<Boolean> =
        secureSettingsRepository
            .intSetting(Settings.Secure.ENABLE_LOCKSCREEN_QUICK_SETTINGS, 1)
            .map { it != 0 }
            .stateIn(applicationScope, SharingStarted.Eagerly, true)
}
