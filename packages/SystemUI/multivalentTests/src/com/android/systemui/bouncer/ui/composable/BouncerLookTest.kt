/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.bouncer.ui.composable

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class BouncerLookTest : SysuiTestCase() {
    @Test
    fun withRoom_theDistancesAreWhole() {
        assertThat(bouncerGapScale(height = 800f, fixed = 500f, gaps = 200f)).isEqualTo(1f)
    }

    @Test
    fun withLessRoom_theDistancesShrinkAndNotTheKeys() {
        assertThat(bouncerGapScale(height = 600f, fixed = 500f, gaps = 200f)).isEqualTo(.5f)
    }

    @Test
    fun withoutRoom_thereAreNoDistances() {
        assertThat(bouncerGapScale(height = 400f, fixed = 500f, gaps = 200f)).isEqualTo(0f)
        assertThat(bouncerGapScale(height = 400f, fixed = 300f, gaps = 0f)).isEqualTo(1f)
    }
}
