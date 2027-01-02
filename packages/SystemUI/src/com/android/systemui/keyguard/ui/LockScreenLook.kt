/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.android.systemui.style.SystemStyle
import com.android.systemui.style.SystemStyle.Part
import com.android.systemui.style.rememberSystemStyle

/**
 * Where things are on the lock screen of a [SystemStyle]. The places are those of HyperOS 4,
 * ColorOS 17 and One UI 9, measured on pictures of them.
 */
enum class LockScreenLook(
    val lockIcon: LockIconPlace,
    /** From the nearest corner of the screen to the middle of a shortcut. */
    val shortcutCenter: DpOffset,
    /** From the lower edge of the screen to the middle of the hints between the shortcuts. */
    private val hintCenter: Dp,
    /** Whether the notifications are at the lower end of their room, and not below the clock. */
    val areNotificationsAtBottom: Boolean = false,
) {
    COLOR_OS(LockIconPlace.BELOW_STATUS_BAR, DpOffset(50.dp, 62.dp), hintCenter = 48.dp),
    ONE_UI(LockIconPlace.UPPER_EDGE, DpOffset(49.dp, 56.dp), hintCenter = 73.dp),
    HYPER_OS(
        LockIconPlace.NONE,
        DpOffset(54.5.dp, 54.5.dp),
        hintCenter = 21.dp,
        areNotificationsAtBottom = true,
    );

    /** From the lower edge of the screen to the room of the hints, which are in its middle. */
    val hintBottom: Dp
        get() = hintCenter - HintHeight / 2

    /** Where the lock is when it is not on the fingerprint sensor. */
    enum class LockIconPlace {
        BELOW_STATUS_BAR,
        UPPER_EDGE,
        /** It can't be seen, but is still there for TalkBack, between the shortcuts. */
        NONE;

        /** How far the middle of the lock is from the top, in pixels. */
        fun centerY(statusBar: Int, screenHeight: Int, density: Float): Int =
            when (this) {
                // 40 dp high, and 4 dp into the status bar
                BELOW_STATUS_BAR -> statusBar + (16 * density).toInt()
                // 24 dp high
                UPPER_EDGE -> (screenHeight * UPPER_EDGE_PART + 12 * density).toInt()
                // Below the notifications, so that it does not take their touches
                NONE -> (screenHeight - 42 * density).toInt()
            }
    }

    companion object {
        private val HintHeight = 48.dp
        private const val UPPER_EDGE_PART = .05f

        /** Null for the lock screen of AOSP. */
        fun of(style: SystemStyle): LockScreenLook? =
            when (style) {
                SystemStyle.COLOR_OS -> COLOR_OS
                SystemStyle.ONE_UI -> ONE_UI
                SystemStyle.HYPER_OS -> HYPER_OS
                SystemStyle.STOCK -> null
            }
    }
}

/** The look that the user chose, null for the lock screen of AOSP. */
@Composable
fun rememberLockScreenLook(): LockScreenLook? =
    LockScreenLook.of(rememberSystemStyle(Part.LOCK_SCREEN))
