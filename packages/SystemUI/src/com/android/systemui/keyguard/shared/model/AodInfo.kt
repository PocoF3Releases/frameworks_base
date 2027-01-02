/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.shared.model

import android.graphics.Color

/**
 * What the user added to the always-on display. Without any of it there is nothing to draw.
 *
 * @param alarmTime when the next alarm rings, in milliseconds since the epoch
 * @param music the title and the artist of what plays
 */
data class AodInfo(
    val text: AodText? = null,
    val alarmTime: Long? = null,
    val music: String? = null,
) {
    val isEmpty: Boolean
        get() = text == null && alarmTime == null && music == null
}

/** The text of the user, in one color or from [startColor] to [endColor]. */
data class AodText(val text: String, val startColor: Int, val endColor: Int) {
    companion object {
        const val MAX_LENGTH = 50

        /** The colors in which a text is drawn. The stored value is the setting for it. */
        const val COLOR_WHITE = 0
        const val COLOR_OWN = 1
        const val COLOR_GRADIENT = 2

        const val DEFAULT_COLOR = Color.WHITE
        /** The same as the gradient of our clocks. */
        val DEFAULT_START_COLOR = 0xFF00E5FF.toInt()
        val DEFAULT_END_COLOR = 0xFFFF2DAA.toInt()

        /** Plain text of one paragraph with at most [MAX_LENGTH] characters, or null if empty. */
        fun clean(text: String?): String? {
            val line =
                text
                    ?.map { if (it.isWhitespace() || it.isISOControl()) ' ' else it }
                    ?.joinToString("")
                    ?.replace(SPACES, " ")
                    ?.trim()
                    .orEmpty()
            if (line.isEmpty()) return null
            // A character outside of the first plane has two parts, which belong together.
            val length = line.codePointCount(0, line.length)
            return if (length <= MAX_LENGTH) line
            else line.substring(0, line.offsetByCodePoints(0, MAX_LENGTH)).trimEnd()
        }

        private val SPACES = Regex(" +")
    }
}
