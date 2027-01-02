/*
 * Copyright (C) 2026 The Evolution X Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.domain.interactor

import android.content.Context
import android.os.UserHandle
import android.provider.Settings
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.qs.panels.data.repository.RemixStyleRepository
import com.android.systemui.qs.pipeline.domain.interactor.CurrentTilesInteractor
import com.android.systemui.qs.pipeline.shared.TileSpec
import com.android.systemui.qs.tiles.RemixBrightnessTile
import com.android.systemui.qs.tiles.RemixMediaTile
import com.android.systemui.qs.tiles.RemixSoundTile
import com.android.systemui.qs.tiles.RemixVolumeTile
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Puts the Remix player and slider tiles at the front of the panel the first time the Remix panel
 * style is picked. The default tile lists do not have them, so the other panel styles keep their
 * own first tiles. They go again when another style is picked.
 *
 * It only acts on a switch to the Remix style, once. A panel that is already Remix when this
 * starts is left as it is, and so is one that has any of the tiles already.
 */
@SysUISingleton
class RemixDefaultTilesInteractor
@Inject
constructor(
    @Application private val context: Context,
    @Application private val scope: CoroutineScope,
    @Background private val bgDispatcher: CoroutineDispatcher,
    private val styleRepository: RemixStyleRepository,
    private val currentTilesInteractor: CurrentTilesInteractor,
) {
    private val started = AtomicBoolean(false)

    /** Starts watching the panel style. Calling it again does nothing. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            // It starts with the style that is already selected, whose tiles are left alone.
            styleRepository.isRemix.withIndex().collect { (index, isRemix) ->
                if (isRemix) {
                    if (index == 0) markUntouched() else if (state() == STATE_NONE) addTiles()
                } else if (state() == STATE_ADDED) {
                    removeTiles()
                }
            }
        }
    }

    private suspend fun addTiles() {
        // The tiles load a moment after the panel starts.
        val tiles = currentTilesInteractor.currentTiles.first { it.isNotEmpty() }
        val present = tiles.map { it.spec.spec }.toSet()
        if (TILES.any { it in present }) {
            setState(STATE_UNTOUCHED)
            return
        }
        TILES.forEachIndexed { index, spec ->
            currentTilesInteractor.addTile(TileSpec.create(spec), index)
        }
        setState(STATE_ADDED)
    }

    /** Takes back what [addTiles] did, so that the other styles have the tiles from before. */
    private suspend fun removeTiles() {
        // At the start of SystemUI there is nothing to remove before the tiles are loaded.
        currentTilesInteractor.currentTiles.first { it.isNotEmpty() }
        currentTilesInteractor.removeTiles(TILES.map(TileSpec::create))
        setState(STATE_NONE)
    }

    private suspend fun markUntouched() {
        if (state() == STATE_NONE) setState(STATE_UNTOUCHED)
    }

    private suspend fun state(): Int =
        withContext(bgDispatcher) {
            Settings.System.getIntForUser(
                context.contentResolver,
                SETTING,
                STATE_NONE,
                UserHandle.USER_CURRENT,
            )
        }

    private suspend fun setState(state: Int) {
        withContext(bgDispatcher) {
            try {
                Settings.System.putIntForUser(
                    context.contentResolver,
                    SETTING,
                    state,
                    UserHandle.USER_CURRENT,
                )
            } catch (_: Throwable) {
                // It asks again at the next switch to the Remix style.
            }
        }
    }

    private companion object {
        const val SETTING = "qs_remix_default_tiles_added"

        /** The tiles were not added yet, or taken out again. */
        const val STATE_NONE = 0

        /** The panel had its own tiles for this, which stay as they are. */
        const val STATE_UNTOUCHED = 1

        /** The tiles are there because of the style, and go with it. */
        const val STATE_ADDED = 2

        val TILES =
            listOf(
                RemixMediaTile.TILE_SPEC,
                RemixBrightnessTile.TILE_SPEC,
                RemixVolumeTile.TILE_SPEC,
                RemixSoundTile.TILE_SPEC,
            )
    }
}
