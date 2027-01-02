/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.sliders.ui

import android.media.AudioManager
import androidx.annotation.DrawableRes
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import com.android.systemui.common.shared.model.Icon as IconModel
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.res.R
import com.android.systemui.volume.VolumePanelStyle

/**
 * The icon of [stream] in the look of the system that [style] is of, or [icon] where it has none,
 * like the one of a mode that silences the stream or the one of a Bluetooth device.
 */
internal fun volumePanelIcon(style: VolumePanelStyle, stream: Int, icon: IconModel): IconModel {
    val own =
        when (style) {
            VolumePanelStyle.ONE_UI -> oneUiIcon(stream, icon.resId)
            VolumePanelStyle.COLOR_OS -> colorOsIcon(stream, icon.resId)
            VolumePanelStyle.HYPER_OS -> hyperOsIcon(icon.resId)
            else -> null
        }
    return own?.let { IconModel.Resource(it, icon.contentDescription) } ?: icon
}

@DrawableRes
private fun oneUiIcon(stream: Int, icon: Int?): Int? {
    val isNotification = stream == AudioManager.STREAM_NOTIFICATION
    return when (icon) {
        R.drawable.ic_volume_media,
        R.drawable.ic_volume_media_low -> R.drawable.ic_volume_panel_oneui_media
        R.drawable.ic_volume_media_mute -> R.drawable.ic_volume_panel_oneui_media_mute
        R.drawable.ic_ring_volume -> R.drawable.ic_volume_panel_oneui_ring
        R.drawable.ic_ring_volume_off ->
            if (isNotification) R.drawable.ic_volume_panel_oneui_notification_mute
            else R.drawable.ic_volume_panel_oneui_ring_mute
        R.drawable.ic_volume_ringer_vibrate ->
            if (isNotification) R.drawable.ic_volume_panel_oneui_notification_vibrate
            else R.drawable.ic_volume_panel_oneui_ring_vibrate
        R.drawable.ic_volume_ringer -> R.drawable.ic_volume_panel_oneui_notification
        R.drawable.ic_volume_ringer_mute -> R.drawable.ic_volume_panel_oneui_notification_mute
        R.drawable.ic_alarm -> R.drawable.ic_volume_panel_oneui_alarm
        R.drawable.ic_volume_alarm_mute -> R.drawable.ic_volume_panel_oneui_alarm_mute
        else -> null
    }
}

/** ColorOS has no icon for notifications that vibrate, they are silent then. */
@DrawableRes
private fun colorOsIcon(stream: Int, icon: Int?): Int? {
    val isNotification = stream == AudioManager.STREAM_NOTIFICATION
    return when (icon) {
        R.drawable.ic_volume_media,
        R.drawable.ic_volume_media_low -> R.drawable.ic_volume_panel_cos_media
        R.drawable.ic_volume_media_mute -> R.drawable.ic_volume_panel_cos_media_mute
        R.drawable.ic_ring_volume -> R.drawable.ic_volume_panel_cos_ring
        R.drawable.ic_ring_volume_off ->
            if (isNotification) R.drawable.ic_volume_panel_cos_notification_mute
            else R.drawable.ic_volume_panel_cos_ring_mute
        R.drawable.ic_volume_ringer_vibrate ->
            if (isNotification) R.drawable.ic_volume_panel_cos_notification_mute
            else R.drawable.ic_volume_panel_cos_ring_vibrate
        R.drawable.ic_volume_ringer -> R.drawable.ic_volume_panel_cos_notification
        R.drawable.ic_volume_ringer_mute -> R.drawable.ic_volume_panel_cos_notification_mute
        R.drawable.ic_alarm -> R.drawable.ic_volume_panel_cos_alarm
        R.drawable.ic_volume_alarm_mute -> R.drawable.ic_volume_panel_cos_alarm_mute
        else -> null
    }
}

@DrawableRes
private fun hyperOsIcon(icon: Int?): Int? =
    when (icon) {
        R.drawable.ic_volume_media,
        R.drawable.ic_volume_media_low -> R.drawable.ic_volume_panel_hyperos_media
        R.drawable.ic_volume_media_mute -> R.drawable.ic_volume_panel_hyperos_media_mute
        R.drawable.ic_volume_ringer -> R.drawable.ic_volume_panel_hyperos_notification
        R.drawable.ic_volume_ringer_mute -> R.drawable.ic_volume_panel_hyperos_notification_mute
        else -> null
    }

/** How much of the near and of the far wave of an icon of One UI can be seen. */
@VisibleForTesting
internal data class OneUiWaves(val near: Float, val far: Float)

/** The waves at [level], from 0 to 1. The one of the ringtone keeps some of its near wave. */
@VisibleForTesting
internal fun oneUiWaves(level: Float, isRing: Boolean): OneUiWaves =
    when {
        level > .5f -> OneUiWaves(near = .5f, far = .5f)
        level > .25f -> OneUiWaves(near = .5f, far = .1f)
        else -> OneUiWaves(near = if (isRing && level > 0f) .3f else 0f, far = 0f)
    }

/** An icon of One UI, where those of the media and of the ringtone have waves for the [level]. */
@Composable
internal fun OneUiVolumeIcon(
    icon: IconModel,
    level: Float,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val isRing = icon.resId == R.drawable.ic_volume_panel_oneui_ring
    val isMedia = icon.resId == R.drawable.ic_volume_panel_oneui_media
    if (!isRing && !isMedia) {
        Icon(icon = icon, tint = { tint }, modifier = modifier)
        return
    }
    val waves = oneUiWaves(level, isRing)
    val near by animateFloatAsState(waves.near, label = "oneUiVolumeNearWave")
    val far by animateFloatAsState(waves.far, label = "oneUiVolumeFarWave")
    // Without its waves the note is in the middle.
    val shift by
        animateFloatAsState(
            if (isMedia && waves.near == 0f) ONE_UI_NOTE_SHIFT else 0f,
            label = "oneUiVolumeNote",
        )
    Box(modifier) {
        Icon(
            icon = icon,
            tint = { tint },
            modifier = Modifier.fillMaxSize().graphicsLayer { translationX = size.width * shift },
        )
        Icon(
            painter =
                painterResource(
                    if (isRing) R.drawable.ic_volume_panel_oneui_ring_wave
                    else R.drawable.ic_volume_panel_oneui_media_wave
                ),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = near },
        )
        Icon(
            painter =
                painterResource(
                    if (isRing) R.drawable.ic_volume_panel_oneui_ring_wave_far
                    else R.drawable.ic_volume_panel_oneui_media_wave_far
                ),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = far },
        )
    }
}

private const val ONE_UI_NOTE_SHIFT = 4.5f / 24
