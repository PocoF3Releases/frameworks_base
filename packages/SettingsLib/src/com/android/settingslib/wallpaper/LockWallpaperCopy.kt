/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.wallpaper

/**
 * The wallpaper of the home screen that SystemUI also set as an own one of the lock screen. While
 * both screens share one wallpaper, they also share what is drawn into it, so the lock screen has
 * such a copy as long as the two are to look different.
 *
 * @param lockId the ID of the copy
 * @param homeId the ID of the wallpaper that it was made from
 */
data class LockWallpaperCopy(val lockId: Int, val homeId: Int) {
    override fun toString() = "$lockId:$homeId"

    /** Whether the phone still has both, so nobody chose another wallpaper since. */
    fun isInUse(lockId: Int, homeId: Int) = lockId == this.lockId && homeId == this.homeId

    enum class Step {
        NONE,
        /** Give the lock screen a copy of the wallpaper of the home screen. */
        COPY,
        /** Remove the copy, so both screens share one wallpaper again. */
        TAKE_BACK,
    }

    companion object {
        /** A secure setting with the copy of the user, or none. */
        const val SETTING = "wallpaper_lock_copy"

        fun parse(value: String?): LockWallpaperCopy? {
            val ids = value?.split(':')?.mapNotNull { it.toIntOrNull() } ?: return null
            return if (ids.size == 2) LockWallpaperCopy(ids[0], ids[1]) else null
        }

        /**
         * What has to be done now. A wallpaper that the user chose for the lock screen always stays.
         *
         * @param lockId the ID of the wallpaper that only the lock screen has, or 0 or less
         * @param copy the last copy that was made
         * @param get reads a secure setting, and gives null without one
         */
        fun nextStep(
            lockId: Int,
            homeId: Int,
            copy: LockWallpaperCopy?,
            isHomeLive: Boolean,
            isDepthOn: Boolean,
            get: (String) -> Int?,
        ): Step {
            // The subject is tied to the wallpaper of now, and covers the effects of it anyway
            if (isDepthOn) return Step.NONE
            val differ =
                WallpaperEffects.read(isLockScreen = true, isDepthOn = false, get) !=
                    WallpaperEffects.read(isLockScreen = false, isDepthOn = false, get)
            return when {
                lockId <= 0 -> if (differ && !isHomeLive) Step.COPY else Step.NONE
                copy?.isInUse(lockId, homeId) == true && !differ -> Step.TAKE_BACK
                else -> Step.NONE
            }
        }
    }
}
