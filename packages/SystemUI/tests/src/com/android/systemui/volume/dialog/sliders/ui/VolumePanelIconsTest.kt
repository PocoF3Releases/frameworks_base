/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.sliders.ui

import android.media.AudioManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.res.R
import com.android.systemui.volume.VolumePanelStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class VolumePanelIconsTest : SysuiTestCase() {
    private fun icon(style: VolumePanelStyle, stream: Int, icon: Int): Int? =
        volumePanelIcon(style, stream, Icon.Resource(icon, null)).resId

    @Test
    fun otherStylesKeepTheIcon() {
        assertThat(
                icon(
                    VolumePanelStyle.MYUI,
                    AudioManager.STREAM_MUSIC,
                    R.drawable.ic_volume_media,
                )
            )
            .isEqualTo(R.drawable.ic_volume_media)
    }

    @Test
    fun theIconOfBluetoothStays() {
        assertThat(
                icon(
                    VolumePanelStyle.ONE_UI,
                    AudioManager.STREAM_MUSIC,
                    R.drawable.ic_volume_media_bt,
                )
            )
            .isEqualTo(R.drawable.ic_volume_media_bt)
    }

    @Test
    fun vibratingStreamsHaveIconsOfTheirOwn() {
        val vibrate = R.drawable.ic_volume_ringer_vibrate
        assertThat(icon(VolumePanelStyle.ONE_UI, AudioManager.STREAM_RING, vibrate))
            .isEqualTo(R.drawable.ic_volume_panel_oneui_ring_vibrate)
        assertThat(icon(VolumePanelStyle.ONE_UI, AudioManager.STREAM_NOTIFICATION, vibrate))
            .isEqualTo(R.drawable.ic_volume_panel_oneui_notification_vibrate)
        assertThat(icon(VolumePanelStyle.COLOR_OS, AudioManager.STREAM_RING, vibrate))
            .isEqualTo(R.drawable.ic_volume_panel_cos_ring_vibrate)
    }

    @Test
    fun theWavesFollowTheLevel() {
        assertThat(oneUiWaves(1f, isRing = false)).isEqualTo(OneUiWaves(.5f, .5f))
        assertThat(oneUiWaves(.45f, isRing = false)).isEqualTo(OneUiWaves(.5f, .1f))
        assertThat(oneUiWaves(.2f, isRing = false)).isEqualTo(OneUiWaves(0f, 0f))
        assertThat(oneUiWaves(.2f, isRing = true)).isEqualTo(OneUiWaves(.3f, 0f))
        assertThat(oneUiWaves(0f, isRing = true)).isEqualTo(OneUiWaves(0f, 0f))
    }
}
