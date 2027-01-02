/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.domain.interactor

import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.clocks.ClockContrast
import com.android.systemui.keyguard.data.repository.fakeKeyguardRepository
import com.android.systemui.keyguard.shared.model.AodInfo
import com.android.systemui.keyguard.shared.model.AodText
import com.android.systemui.kosmos.Kosmos
import com.android.systemui.kosmos.collectLastValue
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
class AodInfoInteractorTest : SysuiTestCase() {

    private val kosmos = testKosmos().useUnconfinedTestDispatcher()
    private val Kosmos.underTest by Kosmos.Fixture { aodInfoInteractor }

    @Test
    fun withoutSetting_nothing() =
        kosmos.runTest {
            val info by collectLastValue(underTest.info)
            setDozing(true)

            assertThat(info).isEqualTo(AodInfo())
            assertThat(info!!.isEmpty).isTrue()
        }

    @Test
    fun text_isOnlyThereWhileDozing() =
        kosmos.runTest {
            val info by collectLastValue(underTest.info)
            put(AodSettings.TEXT, "Hello")
            assertThat(info!!.isEmpty).isTrue()

            setDozing(true)
            assertThat(info!!.text!!.text).isEqualTo("Hello")

            setDozing(false)
            assertThat(info!!.isEmpty).isTrue()
        }

    @Test
    fun text_ofSpaces_isNothing() =
        kosmos.runTest {
            val info by collectLastValue(underTest.info)
            put(AodSettings.TEXT, " \n ")
            setDozing(true)

            assertThat(info!!.isEmpty).isTrue()
        }

    @Test
    fun textColor_followsTheMode() =
        kosmos.runTest {
            val info by collectLastValue(underTest.info)
            put(AodSettings.TEXT, "Hello")
            put(AodSettings.TEXT_COLOR, Color.RED.toString())
            setDozing(true)
            assertThat(info!!.text).isEqualTo(textOf(Color.WHITE, Color.WHITE))

            put(AodSettings.TEXT_COLOR_MODE, AodText.COLOR_OWN.toString())
            assertThat(info!!.text).isEqualTo(textOf(Color.RED, Color.RED))

            put(AodSettings.TEXT_COLOR_MODE, AodText.COLOR_GRADIENT.toString())
            assertThat(info!!.text)
                .isEqualTo(textOf(AodText.DEFAULT_START_COLOR, AodText.DEFAULT_END_COLOR))
        }

    @Test
    fun clean_makesOneParagraph() {
        assertThat(AodText.clean("  one\n\n two\tthree ")).isEqualTo("one two three")
        assertThat(AodText.clean("")).isNull()
        assertThat(AodText.clean(null)).isNull()
    }

    @Test
    fun clean_cutsBetweenCharacters() {
        assertThat(AodText.clean("a".repeat(80))).hasLength(AodText.MAX_LENGTH)
        // Each of them has two parts
        val smileys = "\uD83D\uDE00".repeat(80)
        assertThat(AodText.clean(smileys)).isEqualTo("\uD83D\uDE00".repeat(AodText.MAX_LENGTH))
    }

    private fun textOf(start: Int, end: Int) =
        AodText(
            "Hello",
            ClockContrast.onAlwaysOnDisplay(start),
            ClockContrast.onAlwaysOnDisplay(end),
        )

    private fun Kosmos.setDozing(isDozing: Boolean) {
        fakeKeyguardRepository.setIsDozing(isDozing)
        runCurrent()
    }

    private fun Kosmos.put(name: String, value: String) {
        fakeSettings.putStringForUser(name, value, userRepository.getSelectedUserInfo().id)
        runCurrent()
    }
}
