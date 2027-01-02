/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.domain.interactor

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.keyguard.data.repository.fakeKeyguardRepository
import com.android.systemui.kosmos.Kosmos
import com.android.systemui.kosmos.runCurrent
import com.android.systemui.kosmos.runTest
import com.android.systemui.kosmos.useUnconfinedTestDispatcher
import com.android.systemui.testKosmos
import com.android.systemui.user.data.repository.userRepository
import com.android.systemui.util.settings.fakeSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class AodItemsInteractorTest : SysuiTestCase() {

    private val kosmos = testKosmos().useUnconfinedTestDispatcher()
    private val Kosmos.underTest by Kosmos.Fixture { aodItemsInteractor }

    @Test
    fun withoutSetting_nothingIsHidden() =
        kosmos.runTest {
            setDozing(true)

            assertThat(underTest.isDateHidden.value).isFalse()
            assertThat(underTest.areCardsHidden.value).isFalse()
        }

    @Test
    fun cards_areOnlyHiddenWhileDozing() =
        kosmos.runTest {
            put(AodSettings.SHOW_CARDS, 0)
            assertThat(underTest.areCardsHidden.value).isFalse()

            setDozing(true)
            assertThat(underTest.areCardsHidden.value).isTrue()
            assertThat(underTest.isDateHidden.value).isFalse()
        }

    @Test
    fun clock_isOnlySmallerWhileDozing() =
        kosmos.runTest {
            setDozing(true)
            assertThat(underTest.clockScale.value).isEqualTo(1f)

            put(AodSettings.CLOCK_SIZE, 70)
            assertThat(underTest.clockScale.value).isEqualTo(0.7f)

            setDozing(false)
            assertThat(underTest.clockScale.value).isEqualTo(1f)
        }

    @Test
    fun date_isOnlyHiddenWhileDozing() =
        kosmos.runTest {
            put(AodSettings.SHOW_DATE, 0)
            assertThat(underTest.isDateHidden.value).isFalse()

            setDozing(true)
            assertThat(underTest.isDateHidden.value).isTrue()

            setDozing(false)
            assertThat(underTest.isDateHidden.value).isFalse()
        }

    private fun Kosmos.setDozing(isDozing: Boolean) {
        underTest
        fakeKeyguardRepository.setIsDozing(isDozing)
        runCurrent()
    }

    private fun Kosmos.put(name: String, value: Int) {
        underTest
        fakeSettings.putIntForUser(name, value, userRepository.getSelectedUserInfo().id)
        runCurrent()
    }
}
