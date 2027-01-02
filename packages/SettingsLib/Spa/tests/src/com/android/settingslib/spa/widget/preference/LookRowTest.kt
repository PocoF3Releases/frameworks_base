/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.spa.widget.preference

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LookRowTest {
    @get:Rule val composeTestRule = createComposeRule()

    private fun show(valueWidth: Dp) {
        composeTestRule.setContent {
            TitleWithValue(Modifier.width(200.dp)) {
                Box(Modifier.size(80.dp, 20.dp).testTag("title"))
                Box(Modifier.size(valueWidth, 20.dp).testTag("value"))
            }
        }
    }

    @Test
    fun value_thatFits_isAtTheEndOfTheSameLine() {
        show(valueWidth = 60.dp)

        val value = composeTestRule.onNodeWithTag("value").getUnclippedBoundsInRoot()
        assertThat(value.right.value).isWithin(1f).of(200f)
        assertThat(value.top.value).isWithin(1f).of(0f)
    }

    @Test
    fun value_thatDoesNotFit_isBelowTheTitle() {
        show(valueWidth = 150.dp)

        val value = composeTestRule.onNodeWithTag("value").getUnclippedBoundsInRoot()
        assertThat(value.left.value).isWithin(1f).of(0f)
        assertThat(value.top.value).isWithin(1f).of(20f)
    }
}
