/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.wallpapers

import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.UserHandle
import android.util.Log
import android.util.SparseArray
import com.android.settingslib.wallpaper.LockWallpaperCopy
import com.android.settingslib.wallpaper.LockWallpaperCopy.Step
import com.android.systemui.CoreStartable
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.settings.UserTracker
import com.android.systemui.util.WallpaperDepthUtils
import com.android.systemui.util.concurrency.ThreadFactory
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject

/**
 * Gives the lock screen a copy of a shared wallpaper while an effect is for one screen only, and
 * takes it back afterwards. See [LockWallpaperCopy] for the rules.
 *
 * It is here and not where the effects are chosen, as the wallpaper can also change later, and the
 * effects by a reset or a restored backup.
 */
@SysUISingleton
class LockWallpaperCopyStartable
@Inject
constructor(
    threadFactory: ThreadFactory,
    private val userTracker: UserTracker,
    private val broadcastDispatcher: BroadcastDispatcher,
    private val effectStore: WallpaperEffectStore,
) : CoreStartable {
    /** Setting a wallpaper waits for ImageWallpaper, which draws on the long running thread. */
    private val executor = threadFactory.buildDelayableExecutorOnNewThread(TAG)
    private var pending: Runnable? = null

    private val observer =
        object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) = checkSoon()
        }

    private val wallpaperReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = checkSoon()
        }

    private val userCallback =
        object : UserTracker.Callback {
            override fun onUserChanged(newUser: Int, userContext: Context) = checkSoon()
        }

    override fun start() {
        userTracker.addCallback(userCallback, executor)
        broadcastDispatcher.registerReceiver(
            wallpaperReceiver,
            IntentFilter(Intent.ACTION_WALLPAPER_CHANGED),
            executor,
            UserHandle.ALL,
        )
        executor.execute { effectStore.addObserver(observer) }
        checkSoon()
    }

    /** Waits for the last of several changes, as a look or a backup makes them. */
    @Synchronized
    private fun checkSoon() {
        pending?.run()
        pending = executor.executeDelayed(::check, DELAY_MS)
    }

    private fun check() {
        val user = userTracker.userId
        val manager = WallpaperManager.getInstance(userTracker.userContext)
        if (!manager.isWallpaperSupported) return
        val step =
            effectStore.nextCopyStep(
                user,
                lockId = manager.getWallpaperIdForUser(FLAG_LOCK, user),
                homeId = manager.getWallpaperIdForUser(FLAG_SYSTEM, user),
                isHomeLive = manager.getWallpaperInfo(FLAG_SYSTEM, user) != null,
            )
        if (step == Step.NONE) return

        val depth = WallpaperDepthUtils.get()
        depth?.onSameWallpaperStarted()
        try {
            when (step) {
                Step.COPY -> copy(manager, user)
                else -> {
                    manager.clearWallpaper(FLAG_LOCK, user)
                    effectStore.storeCopy(user, null)
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "$step failed", e)
        } catch (e: RuntimeException) {
            // The service passes on what it dislikes about a picture
            Log.w(TAG, "$step failed", e)
        } finally {
            depth?.onSameWallpaperFinished()
        }
    }

    /** Takes the whole picture with the part for each orientation and for a folded screen. */
    private fun copy(manager: WallpaperManager, user: Int) {
        val homeId = manager.getWallpaperIdForUser(FLAG_SYSTEM, user)
        val original = manager.getWallpaperFile(FLAG_SYSTEM, /* getCropped= */ false)
        val crops =
            if (original != null) manager.getBitmapCrops(FLAG_SYSTEM) else SparseArray<Rect>()
        val picture: InputStream =
            (original ?: manager.getWallpaperFile(FLAG_SYSTEM, user))?.let {
                ParcelFileDescriptor.AutoCloseInputStream(it)
            }
                ?: WallpaperManager.openDefaultWallpaper(userTracker.userContext, FLAG_SYSTEM)
                ?: throw IOException("The wallpaper cannot be read")
        val lockId = picture.use {
            manager.setStreamWithCrops(it, crops, /* allowBackup= */ true, FLAG_LOCK)
        }
        if (lockId > 0) effectStore.storeCopy(user, LockWallpaperCopy(lockId, homeId))
    }

    private companion object {
        const val TAG = "LockWallpaperCopy"
        const val DELAY_MS = 600L
    }
}
