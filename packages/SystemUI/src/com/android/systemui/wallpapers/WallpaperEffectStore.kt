/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.wallpapers

import android.database.ContentObserver
import android.os.SystemProperties
import android.os.UserHandle
import android.provider.Settings
import com.android.settingslib.wallpaper.LockWallpaperCopy
import com.android.settingslib.wallpaper.WallpaperEffectKeys
import com.android.settingslib.wallpaper.WallpaperEffects
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.util.settings.SecureSettings
import com.android.systemui.util.settings.SystemSettings
import javax.inject.Inject

/** What [ImageWallpaper] draws into the picture for each user. Nothing here is for the main thread. */
@SysUISingleton
class WallpaperEffectStore
@Inject
constructor(private val secureSettings: SecureSettings, private val systemSettings: SystemSettings) {

    /** Reads the effects that the lock or the home screen of [user] has now. */
    fun read(user: Int, isLockScreen: Boolean): WallpaperEffects {
        takeOldProperties(user) { SystemProperties.get(WallpaperEffectKeys.OLD_PREFIX + it) }
        return WallpaperEffects.read(isLockScreen, isDepthOn(user)) { number(it, user) }
    }

    private fun isDepthOn(user: Int) =
        systemSettings.getIntForUser(WallpaperEffectKeys.DEPTH_ENABLED, 0, user) != 0

    private fun number(key: String, user: Int) =
        secureSettings.getStringForUser(key, user)?.toIntOrNull()

    /** Whether the lock screen of [user] needs its own copy of the wallpaper now, or no longer. */
    fun nextCopyStep(
        user: Int,
        lockId: Int,
        homeId: Int,
        isHomeLive: Boolean,
    ): LockWallpaperCopy.Step {
        takeOldProperties(user) { SystemProperties.get(WallpaperEffectKeys.OLD_PREFIX + it) }
        val copy =
            LockWallpaperCopy.parse(
                secureSettings.getStringForUser(LockWallpaperCopy.SETTING, user))
        return LockWallpaperCopy.nextStep(lockId, homeId, copy, isHomeLive, isDepthOn(user)) {
            number(it, user)
        }
    }

    fun storeCopy(user: Int, copy: LockWallpaperCopy?) {
        secureSettings.putStringForUser(LockWallpaperCopy.SETTING, copy?.toString(), user)
    }

    /** Whether the wallpaper of [user] is shown larger than the screen, see WallpaperController. */
    fun isZoomed(user: Int): Boolean =
        systemSettings.getIntForUser(Settings.System.WALLPAPER_ZOOM_ENABLED, 1, user) != 0

    /** [observer] hears about every change that can have an effect on [read]. */
    fun addObserver(observer: ContentObserver) {
        for (key in WallpaperEffectKeys.ALL) {
            secureSettings.registerContentObserverForUserSync(key, observer, UserHandle.USER_ALL)
        }
        for (key in listOf(WallpaperEffectKeys.DEPTH_ENABLED, Settings.System.WALLPAPER_ZOOM_ENABLED)) {
            systemSettings.registerContentObserverForUserSync(key, observer, UserHandle.USER_ALL)
        }
    }

    fun removeObserver(observer: ContentObserver) {
        secureSettings.unregisterContentObserverSync(observer)
        systemSettings.unregisterContentObserverSync(observer)
    }

    /**
     * The effects used to be properties for the whole phone. Each user takes them over once, and
     * keeps what they chose since. [property] reads one by its short name.
     */
    @Synchronized
    internal fun takeOldProperties(user: Int, property: (String) -> String?) {
        if (secureSettings.getIntForUser(WallpaperEffectKeys.STEP_DONE, 0, user) == 1) return
        for ((key, value) in WallpaperEffectKeys.fromProperties(property)) {
            if (secureSettings.getStringForUser(key, user) == null) {
                secureSettings.putStringForUser(key, value, user)
            }
        }
        secureSettings.putIntForUser(WallpaperEffectKeys.STEP_DONE, 1, user)
    }
}
