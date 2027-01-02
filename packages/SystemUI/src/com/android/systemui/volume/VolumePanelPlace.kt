/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume

import android.content.res.Configuration
import android.content.res.Resources
import android.view.Gravity
import android.view.Window

/** Whether the panels are at a height of their own here, and not in the middle of their edge. */
internal val Resources.isPhoneUpright: Boolean
    get() =
        configuration.orientation != Configuration.ORIENTATION_LANDSCAPE &&
            configuration.smallestScreenWidthDp < TABLET_WIDTH_DP

/**
 * Puts the window [edge] pixels from the side of the screen that the panel is at. [top] is from the
 * upper edge of the whole screen, which is where the windows of the panel count from, or null for
 * the middle.
 */
internal fun Window.placePanel(isLeft: Boolean, edge: Int, top: Int?) {
    attributes =
        attributes.apply {
            gravity =
                (if (isLeft) Gravity.LEFT else Gravity.RIGHT) or
                    (if (top == null) Gravity.CENTER_VERTICAL else Gravity.TOP)
            x = edge
            y = top ?: 0
        }
}

/** Where the bar of One UI begins on a screen of [screenHeight], closed and opened. */
internal fun oneUiBarTop(screenHeight: Int, barHeight: Int): Int =
    ((screenHeight - barHeight) * ONE_UI_BAR_TOP).toInt()

/** The height of the whole screen, with the bars of the system. */
internal val Window.screenHeight: Int
    get() = windowManager.currentWindowMetrics.bounds.height()

private const val TABLET_WIDTH_DP = 600
private const val ONE_UI_BAR_TOP = .34f
