/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.clocks

/** What the format of a TextClock shows, see android.text.format.DateFormat. */
internal object ClockPattern {
    private const val TIME = "hHkKms"
    private const val DATE = "yMLdEc"

    /** Whether [pattern] has a part of the date, and nothing of the time. */
    fun isDate(pattern: CharSequence?): Boolean {
        var isQuoted = false
        var hasDate = false
        for (char in pattern ?: return false) {
            when {
                char == '\'' -> isQuoted = !isQuoted
                isQuoted -> {}
                char in TIME -> return false
                char in DATE -> hasDate = true
            }
        }
        return hasDate
    }
}
