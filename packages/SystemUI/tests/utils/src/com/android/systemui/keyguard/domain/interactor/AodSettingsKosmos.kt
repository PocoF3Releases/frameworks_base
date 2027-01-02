/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.domain.interactor

import com.android.systemui.kosmos.Kosmos
import com.android.systemui.kosmos.Kosmos.Fixture
import com.android.systemui.util.settings.data.repository.userAwareSecureSettingsRepository

val Kosmos.aodSettings by Fixture { AodSettings(userAwareSecureSettingsRepository) }
